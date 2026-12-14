# CSDN 发布信息（发稿前先看，正文从下一节开始）

**主标题（推荐）**

> 别把 AI 应用写成一个大 Prompt：拆解 MaxKB4j 的 Java 工作流引擎

**备选标题**

1. 38 种节点、四级变量作用域、默认拒绝的脚本沙箱：MaxKB4j 工作流引擎是怎么设计的
2. 从"单轮问答"到"业务系统"：用 Java 工作流引擎编排 AI 应用（MaxKB4j 实现）
3. 并行分支、循环、人机交互、多 Agent：一个工作流引擎该有的样子

**标签**

`Java`、`Spring Boot`、`工作流`、`Agent`、`大模型`、`LLM`、`低代码`、`RAG`、`开源`、`LangChain4j`

**其他**

- 封面图：`image/social-preview.png`；正文首图可放 `image/maxkb4j.gif`
- 勾选「原创」，摘要用正文开头前 100 字
- 建议发布时间：工作日 20:00–22:00，或周六上午 10:00；与 RAG 篇**间隔 3–5 天**发布，避免自己和自己抢流量
- 文中代码均来自源码，建议贴成代码块
- 数据口径（发稿当天复核）：Gitee 1.9K Star / 570 Fork / GVP / 最新版本 v2.10.7（2026-11-09）

---

# 别把 AI 应用写成一个大 Prompt：拆解 MaxKB4j 的 Java 工作流引擎

很多 AI 应用最后都长成了同一个样子：**一个几千字的 System Prompt，里面塞满"你要先判断用户意图，如果问的是 A 就……如果问的是 B 就……"**，然后祈祷模型别搞混。

这种写法的问题不是模型不行，而是**你把一段业务流程硬编码进了自然语言里**。改一个分支要改 Prompt、测试靠手动点、出了错不知道卡在哪一步、流程一长模型就开始丢指令。

真实业务本来是流程：判断意图 → 查知识库 → 查不到再查数据库 → 调外部接口 → 按结果分支回复 → 必要时反过来问用户补充信息。把这些用代码写死可以，但每次调整都要发版；**更合理的做法是把它变成一张可编排、可观测、可复用的图**——这就是工作流引擎。

MaxKB4j（Java 21 + Spring Boot 3 的开源 LLMOps 平台，Gitee 1.9K Star / GVP 项目）的工作流引擎就是干这个的。这篇文章不讲怎么拖节点，而是讲**引擎本身是怎么设计的**：怎么调度、变量怎么流转、节点怎么扩展、怎么保证安全。

## 一、引擎整体结构

```
前端编排（LogicFlow：节点 + 边）
   → WorkflowConfiguration（节点/边/模式的静态配置）
   → WorkflowFactory / ChatWorkflowBuilder（构建成不可变的工作流实例）
   → NodeChainRunner（分层调度）+ NodeLifecycleExecutor（单节点生命周期）
   → WorkflowOutputManager（流式输出 / 答案聚合 / 运行时详情）
```

两个容易被忽略的设计点：

**1. 工作流有两种形态，不只是对话。**

```java
public boolean needsOut() {
    WorkflowMode mode = configuration.getWorkflowMode();
    return mode == WorkflowMode.APPLICATION || mode == WorkflowMode.APPLICATION_LOOP;
}
```

`ChatWorkflow`（应用/对话）有流式输出通道；`KnowledgeWorkflow`（知识库）**没有输出**，知识库参数作为全局变量注入上下文。后者意味着"文档入库"这件事本身也能编排——什么时候解析、怎么分段、哪些段落写入知识库，都可以是流程里的节点。这是它和多数"对话编排工具"的差别。

**2. 节点是"类型 + 处理器 + 创建器"三件套。**

`NodeType` 枚举定义了 **38 种节点类型**，对应 32 个处理器实现。节点类（`node/impl`）负责承载配置与上下文，处理器（`handler/node/impl`）负责执行逻辑，两者分离。

## 二、执行模型：分层并行 + 递归推进

这是引擎最有技术含量的部分。`NodeChainRunner` 的调度逻辑很简洁：

```java
public void run(W workflow, List<INode> nodeList) {
    if (nodeList == null || nodeList.isEmpty()) return;
    long timeoutMinutes = 10;   // 节点执行超时，默认 10 分钟
    for (ScheduledNode scheduled : schedule(workflow, nodeList)) {
        AbsNode node = scheduled.node();
        try {
            List<INode> nextNodeList = scheduled.future().get(timeoutMinutes, TimeUnit.MINUTES);
            run(workflow, nextNodeList);          // 递归执行后继链
        } catch (TimeoutException e) {
            lifecycleExecutor.timeout(workflow, node, scheduled.future(), timeoutMinutes);
        } catch (ExecutionException e) {
            lifecycleExecutor.reportError(workflow, node, NodeLifecycleExecutor.unwrapException(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;                                 // 线程被中断，整条链停止推进
        }
    }
}
```

读这段代码能看出几个设计取舍：

**同一批节点异步执行，批次之间串行推进。** `schedule()` 把这一批节点全部提交执行（每个节点一个 `CompletableFuture`），然后逐个等待并递归执行它们的后继。这意味着**并行分支是真的并行**，而需要依赖上游结果的节点一定在上游完成之后才执行——`NodeDependencyChecker.dependenciesNotExecuted()` 负责把关。

**条件分支不命中的链路被标记为 SKIP 并向后传播。**

```java
if (NodeStatus.READY.getStatus() == node.getStatus()) {
    scheduledNodes.add(new ScheduledNode(node, lifecycleExecutor.execute(workflow, node)));
} else if (NodeStatus.SKIP.getStatus() == node.getStatus()) {
    scheduledNodes.add(new ScheduledNode(node, lifecycleExecutor.skip(workflow, node)));
}
```

不是"执行了再判断要不要用"，而是**整条不命中的支路直接不执行**。分支多了以后，这对性能和成本都是实打实的节省。

**单节点故障不拖垮整条流程。** 某个节点抛异常，只上报该节点（`reportError`），其余节点的调度继续；超时同理，走 `timeout` 结算后接着调度下一个。只有线程本身被中断（`InterruptedException`）时才 `break`，整条链停止推进。

**超时处理有个真实的坑，注释里写得很清楚：**

```java
// 交由执行器超时结算：恰一次上报，并同步取消上游 future 以切断节点底层流，
// 避免 CompletableFuture.cancel(true) 不中断底层流、迟到完成又触发二次回调的缺陷
```

大模型节点是流式的，`CompletableFuture.cancel(true)` 并不会真的切断底层 HTTP 流——如果不处理，超时后的迟到响应会再触发一次回调，答案里就可能出现重复内容。所以这里做了"恰一次上报 + 取消上游 future"的双重结算。**这种问题只有真正上过生产才会踩到。**

## 三、变量：四级作用域 + 模板渲染

工作流里最常打交道的就是变量。MaxKB4j 的变量分四级作用域：

| 作用域 | 引用格式 | 用途 |
|:--|:--|:--|
| 全局 | `global.xxx` | 整个流程共享 |
| 对话 | `chat.xxx` | 多轮会话内共享 |
| 循环 | `loop.xxx` | 循环体内共享 |
| 节点 | `节点名.变量名` | 节点自己的输出 |

在 Prompt 里用 `{{变量名}}` 引用，由 `TemplateRenderer` 渲染：

```java
/**
 * 渲染模板：使用 {{variable}} 格式引用变量
 */
public String render(String prompt, Map<String, Object> addVariables) {
```

`VariableResolver.getPromptVariables()` 会把所有作用域合并成一张 `"scope.variable" → value` 的表。这里有个细节：**变量值为 null 时会被渲染成 `*`**，而不是空字符串——避免 Prompt 里出现"用户姓名："后面什么都没有，模型把空白当成有效信息。

`getFlowVariables()` 则按作用域分组返回，专门给前端做"选择引用字段"的下拉列表——**编辑器能列出的可引用变量，和运行时实际能解析的变量是同一份数据源**，不会出现"配的时候选得到、跑的时候取不到"。

配合三个变量节点：赋值、聚合、拆分。其中拆分节点会先把字符串尝试解析为 JSON，再用 JSONPath 表达式拆出多层级字段——上游接口返回的结构化数据可以就地拆成多个变量，不用写代码。

## 四、38 种节点覆盖了什么

按用途分个组：

| 类别 | 节点 |
|:--|:--|
| **AI 推理** | LLM、智能聊天、意图分类、参数提取、问题生成 |
| **知识检索** | 知识库搜索、多路召回（Reranker）、知识库写入、文档内容提取、文档分段 |
| **流程控制** | 条件分支、循环（开始 / 继续 / 跳出）、变量赋值 / 聚合 / 拆分 |
| **外部调用** | HTTP 请求、MCP、工具、工具库、自定义函数、NL2SQL、数据库、本地 / Web 数据源 |
| **人机交互** | 表单收集、用户选择 |
| **多模态** | 图片理解、图片生成、语音转文字、文字转语音 |
| **编排** | 应用节点（调用另一个智能体）、ECharts 图表 |

几个值得单独说的：

**循环节点支持两种模式**，上限 1000 次：

```java
private static final int MIN_LOOP_COUNT = 1;
private static final int MAX_LOOP_COUNT = 1000;
```

`ARRAY` 模式遍历数组，`LOOP` 模式配合 `LoopContinue` / `LoopBreak` 做条件循环。循环体本身是一段子流程（`loopBody`），由 `WorkflowFactory` 构建成子工作流执行，循环内的流式输出通过 `LoopMessageForwarder` 透出——**循环里的中间结果用户能实时看到**，不是等全部跑完才出结果。

**NL2SQL 节点**让"问数据"不用为每张表写接口：自然语言 → SQL → 查库 → 结果回到流程里继续编排。

**MCP 节点**把外部 MCP 工具作为节点挂进流程；**应用节点**把另一个智能体应用作为节点调用（下面细说）。

## 五、人机交互：AI 反过来问你

传统流程是"用户问、AI 答"。但很多业务需要 AI 主动收集信息：报修要问设备型号和故障现象，询价要问数量和地区。

`FormNodeHandler` 的实现是**两态**的：

```java
if (formData != null) {
    nodeVariable.put(FormField.IS_SUBMIT, true);
    nodeVariable.put(FormField.FORM_DATA, new JSONObject(formData));
    nodeVariable.putAll(formData);      // 表单字段直接成为可引用变量
} else {
    // 未提交：渲染 <form-render> 标签，前端展示表单等待用户填写
    String formRender = "<" + FormField.FORM_RENDER_TAG + ">" + formSetting + "</" + FormField.FORM_RENDER_TAG + ">";
    ...
}
```

用户填完提交，表单字段直接进节点变量，后续节点用 `{{表单节点.字段名}}` 引用。**流程在这里"暂停"等一个人"，而不是把多轮追问塞进 Prompt 里让模型自己猜**。

## 六、多 Agent 协作是怎么落地的

"多 Agent"这个词被讲得很玄，但在 MaxKB4j 里它的实现很朴素：**应用节点 + 变量作用域**。

`ApplicationNodeHandler` 继承自 `StreamNodeHandler`，在工作流里以异步方式（`CompletableFuture` + `TaskExecutor`）调用另一个应用，被调用的应用有自己独立的提示词、知识库和工具。配合条件分支、循环、变量聚合，就构成了多智能体协作的常见形态：

- **串行流水线**：意图分类 → 路由到"数据分析师"Agent 或"客服"Agent → 汇总；
- **并行扇出**：循环遍历一组任务，分派给多个子 Agent，再聚合结果；
- **主从结构**：主流程负责拆解任务、调度子 Agent、校验并汇总输出。

需要说清楚的是：这里的"协作"靠的是**流程编排和变量传递**，不是一个独立的"记忆总线"组件。好处是行为可预测、可调试；代价是 Agent 之间的自主协商能力有限——它更像流水线，而不是自由对话的群体智能。

## 七、安全：两个必须讲清楚的底座

工作流让 AI 能调接口、查数据库、执行脚本，**安全边界就是生命线**。

**NL2SQL：规范化为单条只读 SELECT，而且执行的是规范化后的 SQL。**

```java
// 解析校验并规范化为单条只读 SELECT，执行规范化后的 SQL 而非原始输入
// 拒绝多语句注入、SELECT INTO、数据修改型 CTE、DDL、FOR UPDATE
```

具体防线（`DatabaseUtil`）：

- 快速失败：只放行 `SELECT` / `WITH` / 括号包裹的查询；
- **拒绝多语句**——`select id from users; drop table users` 这种经典注入直接被拦；
- 拒绝 `SELECT INTO`——在 PostgreSQL / SQL Server 上它会真的建表写数据；
- 拒绝数据修改型 CTE、DDL、`FOR UPDATE`；
- 事务级只读兜底（注释里也诚实地写了：`setReadOnly` 在 autocommit 下对 PostgreSQL 不生效，所以不能只靠它）。

**自定义函数节点：Groovy 沙箱，默认拒绝。**

```java
/**
 * 安全模型：默认拒绝（deny-by-default），只允许白名单中的类和方法。
 */
public final class GroovySandboxPolicy {
```

类、方法、构造器、静态方法**全部走白名单**，不在白名单里的调用一律拒绝，危险的变更方法被显式移出白名单。也就是说：用户能在平台上写脚本，但脚本碰不到 `Runtime.exec`、`ProcessBuilder` 这类东西。

超时也做了三层，光靠白名单挡不住死循环：

```java
// GroovyScriptExecutor
private static final int EXECUTION_TIMEOUT_SECONDS = 60;

Future<Object> future = SCRIPT_EXECUTOR.submit(() -> { /* 脚本执行 */ });
try {
    return future.get(executionTimeoutMillis, TimeUnit.MILLISECONDS);
} catch (TimeoutException e) {
    future.cancel(true);
    throw new SecurityException(...);   // 60 秒到点直接掐
}
```

1. 执行前先做**危险 token 静态扫描**，命中直接抛 `SecurityException`，不进沙箱；
2. 运行期由白名单拦截器接管，SandboxTransformer 已把检查织进字节码；
3. **60 秒硬超时**，`future.cancel(true)` 掐断任务。

第 3 点有个容易忽略的坑：`while (true) {}` 里没有任何方法调用，线程中断对它是无效的。所以编译期额外注入了 `ThreadInterrupt` AST 转换，在循环和方法入口插 `Thread.currentThread().isInterrupted()` 检查，让这类脚本也能被取消。执行池是固定的单线程 daemon 池——超时只中断当前任务，不关闭重建，避免不响应中断的脚本不断遗留 Worker。相同脚本只编译一次（`GroovyScriptCache`），但每次执行新建 `Script` 实例保证隔离。

## 八、可观测：跑完能看到什么

流程编排工具最怕"跑完了不知道发生了什么"。MaxKB4j 这边：

- **`ExecutionTracker`** 记录已执行节点的顺序（`executionPath`）和每个节点的开始时间戳——哪一步慢、走的哪条分支，一目了然；
- **`runtimeDetails()`** 输出每个节点的运行时详情；
- **`getAnswers(chatRecordId)`** 聚合所有已执行节点的答案，配合"结果节点"标记（`isResult`），可以指定哪些节点的输出算最终答案；
- **异常也进详情**：`DetailRecordingResolver` 把异常信息记录到节点详情里，而不是只打一行日志。

## 九、无人值守：触发器

流程不一定要等人来触发。MaxKB4j 的触发器模块（`maxkb4j-trigger`）按 `TriggerType` 分两类入口：

- **定时触发（SCHEDULED）**：按 `ScheduleType` 支持每日 / 每周 / 每月指定时间点，或按分钟 / 小时固定间隔；下次执行时间由 `NextRunTimeCalculator` 算出并落到 `nextRunTime` 字段，调度器据此重排（`rescheduleTrigger`）。典型场景是每天早上自动跑一遍流程生成日报；
- **事件触发（EVENT）**：`POST /trigger/v1/webhook/{id}`，外部系统事件直接触发流程（比如 CRM 新线索进来 → 自动跑客户画像分析）。Webhook 侧带**访问频率限制**（窗口计数器）和 token 鉴权——毕竟这是一个能被外部调用的执行入口。

需要说清楚的是：定时触发走的是"每日/每周/每月/间隔"四种模式，**不是 cron 表达式**——想配"每个工作日 9:30"这种 cron 语义，目前得用每日 + 流程内条件判断来绕。

## 十、扩展一个节点需要多久

这是 Java 团队最关心的。答案是**写两个类，不用改任何注册表**：

```java
@NodeHandlerType(NodeType.MCP)
@Component
public class McpNodeHandler extends AbsNodeHandler { ... }
```

`NodeHandlerAutoRegistrar` 在 Spring 单例就绪后自动扫描所有带 `@NodeHandlerType` 的 `INodeHandler` Bean，注册进 `NodeCenter`。节点类同理用 `@NodeCreatorType` 标注，由 `NodeCreatorAutoRegistrar` 自动注册——注释里提到，这替代了早先手写的 `register(NodeType.X, XNode::new)` 注册表。

有个细节体现了工程经验：注册器用的是 `SmartInitializingSingleton` 而不是 `BeanPostProcessor`，因为 BPP 会在创建期强制提前实例化 AspectJ 的 AutoProxyCreator，进而连带提前实例化 Sa-Token 的 advisor，触发"is not eligible for getting processed by all BeanPostProcessors"警告。**这类问题只有踩过才知道。**

仓库里有 32 个现成的处理器实现可以照着写，节点上下文、结果写回、详情记录、异常处理都有现成基类。

## 十一、5 分钟跑起来

```bash
docker compose up -d
```

三个镜像（应用、pgvector、mongo）都来自阿里云杭州仓库，国内拉取不用配加速。

访问 `http://localhost:8080/admin/login`，账号 `admin`。初始密码有两种来源：在项目根目录 `.env` 里写 `SYSTEM_DEFAULT_PASSWORD=你的密码`；**不设置时首次启动会自动生成随机口令并打印到日志**，同时写进容器内 `/root/.maxkb4j`（compose 里挂载到 `./data`，容器重建不丢）。JWT 密钥同理——不配也会自动生成并持久化到数据库。

一个提醒：配置文件里给这个变量留了兜底值，所以**生产部署请显式设置 `SYSTEM_DEFAULT_PASSWORD`，不要依赖默认值**（`docker-compose.yml` 里已经把它默认置空，compose 方式启动不受影响）。

在线 Demo：http://43.143.235.194:8080/ ，账号 `demo` / 密码 `demo@123456`（普通用户权限）。

## 十二、诚实说边界

- **节点超时目前是固定 10 分钟**（`NodeChainRunner` 里的常量），不是每个节点可配；
- **并行粒度是"同批节点"**，由拓扑分层决定，不是可以任意指定并发度的调度器；
- **循环上限 1000 次**，超过需要在流程外分批；
- **知识库工作流没有流式输出**，它面向的是入库流水线而不是交互；
- **Groovy 沙箱是严格白名单**，写脚本时容易遇到"这个方法被拒"的情况——这是安全的代价，需要按白名单调整写法；
- **定时触发不支持 cron 表达式**，只有每日 / 每周 / 每月 / 固定间隔四种模式；
- **多 Agent 靠编排和变量传递实现**，没有独立的记忆总线，Agent 之间不能自主协商。

## 十三、适合谁

- 以 Java 为核心栈，想把 AI 能力编排进现有业务系统的团队；
- 需要**私有化部署**、流程和数据都不出内网的企业；
- 受够了"一个大 Prompt 塞所有逻辑"、想要可观测、可调试、可复用的 AI 应用结构的开发者；
- 想学习 AI 工作流引擎是怎么设计的 Java 工程师。

## 写在最后

项目地址：

- Gitee（主仓库）：https://gitee.com/taisan/MaxKB4j
- GitHub：https://github.com/taishan666/MaxKB4j

后端 GPLv3 开源（Web 控制台前端为 open-core 商业许可，以预构建产物分发）。项目由个人开发者维护，没有公司背书也没有融资。如果它正好解决了你的问题，欢迎去 Gitee 点个 Star；遇到问题或想要的功能直接开 Issue，PR 也欢迎（提交到 dev 分支）。

---

**你现在的 AI 应用是"一个大 Prompt"，还是已经编排成流程了？** 如果在用工作流引擎，欢迎在评论区聊聊你踩过的坑——尤其是节点超时、变量作用域、循环这几类问题，我很想看看别人是怎么处理的。
