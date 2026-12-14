# CSDN 发布信息（发稿前先看，正文从下一节开始）

**主标题（推荐）**

> RAG 效果差，多半是文档没解析好：拆解 MaxKB4j 的 PDF/Word 解析、分段与混合检索全链路

**备选标题**

1. 表格被切碎、图片被丢掉、扫描件读不出？MaxKB4j 的 RAG 文档解析是怎么填这些坑的
2. 从 PDF 表格提取到 RRF 混合检索：Java 原生 RAG 平台 MaxKB4j 的检索效果是怎么堆出来的
3. 为什么你的 RAG 答不准：解析、分段、检索三层都做对了吗？（附 MaxKB4j 实现）

**标签**

`RAG`、`Java`、`Spring Boot`、`大模型`、`知识库`、`文档解析`、`PDF`、`向量检索`、`LangChain4j`、`开源`

**其他**

- 封面图：`image/social-preview.png`；正文首图可放 `image/maxkb4j.gif`
- 勾选「原创」，摘要直接用正文开头前 100 字
- 建议发布时间：工作日 20:00–22:00，或周六上午 10:00
- 文中代码片段均来自源码，**建议贴成代码块**（CSDN 上带可验证代码的文章收藏率明显更高）
- 文末「支持项目」一节若担心平台判定营销，可整体删除
- 数据口径（发稿当天复核）：Gitee 1.9K Star / 570 Fork / GVP / 最新版本 v2.10.7（2026-11-09）

---

# RAG 效果差，多半是文档没解析好：拆解 MaxKB4j 的 PDF/Word 解析、分段与混合检索全链路

做 RAG 的人几乎都经历过同一个循环：模型换了一轮又一轮，Prompt 调了十几版，答案还是答不准。然后开始怀疑向量模型不够强。

但很多时候，**问题根本不在模型，而在喂进去的东西**。你回忆一下这几个场景是不是很眼熟：

- 一份带表格的产品手册，问答系统把表格切成了三段，表头和内容分了家，回答里出现"保修期：见上表"这种废话；
- 文档里的架构图、流程图被整个丢掉，用户问"接线图在哪"，系统说找不到；
- 扫描版 PDF 传进去，解析结果是空的；
- 用户问的是"XX-3000 型号的故障码"，向量检索完全召回不到——因为这是精确关键词，不是语义相似。

这几类问题，**一个都轮不到大模型来背**。它们分别出在解析、分段、检索三层。

所以这篇文章不讲 Prompt，也不讲 Agent，只讲一件事：**MaxKB4j 这个 Java 原生 RAG 平台，是怎么在解析、分段、检索这三层上把效果堆起来的**。我会把每层的设计取舍讲清楚，并附上源码位置，你可以对照自己的实现看。

先给全链路总览：

```
文档 → 解析（8 种格式）→ 清洗 → 分段（原子块保护）→ 嵌入（上下文增强 + 图文融合）
     → 索引（pgvector + MongoDB 全文）→ 检索（双路召回 + RRF 混合 + 3 倍超采样）
     → 重排（Reranker）→ 注入（带引用编号的紧凑 JSON）→ 答案可溯源
```

## 一、解析层：8 种格式，PDF 和 Word 是重点

| 格式 | 解析方式 |
|:--|:--|
| PDF | OpenDataLoader（版面分析）+ 扫描件自动降级本地 OCR |
| Word（.doc / .docx） | Apache Tika → XHTML → 自研 Markdown 转换器 |
| Excel（.xls / .xlsx） | EasyExcel 流式读取，每个 sheet 一张表 |
| PPT（.ppt / .pptx） | Apache Tika |
| HTML（.html / .htm） | flexmark 转 Markdown |
| Markdown / CSV / TXT | Tika / LangChain4j 文本解析 |

统一输出为 **Markdown**——这是整个设计的关键：只有把各种格式先归一化成 Markdown，后续的分段才能做语义级保护（表格、代码块、图片语法都能被识别）。如果解析阶段就退化成纯文本，表格结构一旦丢失，后面再聪明也救不回来。

### 1.1 PDF：双引擎，扫描件自动降级 OCR

PDF 解析有两条路径，`PdfParser` 会先判断走哪条：

```java
try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
    if (isScanned(document)) {
        log.info("PDF 全部为扫描页，改用 OCR 引擎提取文本");
        return ocr(document, workDir);
    }
}
return parseWithOpenDataLoader(pdfPath, workDir);
```

**判定逻辑很克制**：`isScanned()` 逐页用 `PDFTextStripper` 抽文本，只有**所有页面**的有效文本都低于阈值，才判定为整份扫描件。这个设计是刻意的——如果"有一页没文字就 OCR"，混合文档会被拖进慢路径，而且版面结构全丢。

**正常路径**走 OpenDataLoader，配置里能看到几个讲究的选择：

```java
config.setGenerateMarkdown(true);
config.setAddImageToMarkdown(true);          // 图片写进 Markdown
config.setImageOutput(Config.IMAGE_OUTPUT_EXTERNAL);
config.setImageFormat(Config.IMAGE_FORMAT_PNG);
config.setReadingOrder(Config.READING_ORDER_XYCUT);  // 版面阅读顺序
```

`READING_ORDER_XYCUT` 是版面分析里的经典算法——对双栏 PDF、图文混排页面，能按人眼阅读顺序还原段落顺序，而不是按 PDF 内部的绘制顺序（那通常是乱的）。解析完成后，`replaceImageLinks()` 把 Markdown 里的相对图片路径替换成上传 OSS 后的 URL，**图片位置保持原样**。

**OCR 路径**用本地 ONNX 的 PP-OCR V4 推理引擎，逐页渲染成图片再识别，不依赖外部服务（数据不出内网）。因为推理引擎不是线程安全的，调用处加了锁串行执行。

### 1.2 Word：图片和表格都不丢

Word 是企业文档里最常见、也最容易被解析烂的格式。`DocParser` 的做法是 Tika → XHTML → **自己写的 XHTML 到 Markdown 转换器**（没用现成库，因为要处理图片回填）。

**图片提取**：自定义 `EmbeddedDocumentExtractor`，只拦截 `image/*` 类型的内嵌资源，把字节存进 map；转换时遇到 `<img src="embedded:xxx">`，就把对应字节上传 OSS，输出成 `![](https://...)`。**图片和它在文档里的位置关系被完整保留**——这是后面"图文融合检索"能成立的前提。

同时配置了 `OfficeParserConfig.setIncludeHeadersAndFooters(false)`，页眉页脚直接不进正文——这类重复噪声进了知识库，会污染检索结果。

**表格提取**：`parseTableToMarkdown()` 做了几件容易被忽略、但不做就会出错的事：

- 递归找 `thead` / `tbody` / `tfoot` 下的 `tr`（很多转换器只找直接子元素，Word 转出的 XHTML 常常带 `tbody` 包裹，一漏就是整张表丢失）；
- 表头判定：首行含 `<th>` 视为表头；**没有 `<th>` 也把第一行当表头**（Word/PDF 转出的 XHTML 经常全用 `td`）；
- 单元格内容转义 `|`、换行替换成空格——否则单元格里的一个竖线就能把整张 Markdown 表的结构搞崩；
- 列数补齐：按最大列数对齐所有行，缺的补空，避免渲染错位。

顺带说一个诚实的限制：**单元格里的嵌套表格会被跳过**，Word 的粗体/斜体格式也不保留（只保留语义结构，不保留视觉样式）。这两点是有意取舍——保留视觉样式对检索没帮助，反而增加噪声。

### 1.3 Excel：流式读取，每个 sheet 一张表

`ExcelParser` 用 EasyExcel 的 `AnalysisEventListener` 流式解析，**不把整个工作簿读进内存**，大文件不会 OOM。每个 sheet 独立输出一张带表头的 Markdown 表，单元格里的 `|` 转义、换行转 `<br>`。

## 二、分段层：为什么你的表格会被切碎

解析出 Markdown 之后，分段是第二个"隐形杀手"。常见的固定长度切分会把表格切成两半、代码块切成两半、图片链接切成两半——**切的时候不报错，等到回答时才发现信息碎了**。

`DocumentSplitServiceImpl` 的核心思路是：**先识别不可分割的语义单元，再对剩下的文本做切分**。

### 2.1 块级原子块：表格 / 代码块 / 引用块整体不切

```java
private static final String BLOCK_OPEN = "{{BLOCK:";
private static final String BLOCK_CLOSE = "{{/BLOCK}}";
private static final String BLOCK_CODE = "CODE";
private static final String BLOCK_QUOTE = "QUOTE";
private static final String BLOCK_TABLE = "TABLE";
```

识别出的块被包成 `{{BLOCK:TABLE}}...{{/BLOCK}}` 这样的标记，整体作为一个分段保留，**不参与长度切分，也不参与清洗**。

"不参与清洗"这一点值得展开：清洗规则里有"多个空行折叠成一个"，如果对表格块也这么做，**两张相邻的表格会被粘连成一张表**；代码块里的缩进也会被压缩。所以块内内容原样保留。

### 2.2 跨页表格：容忍最多 3 行杂质

PDF 转 Markdown 时，跨页表格中间会夹进页脚、空行、单元格折行。严格匹配"连续都是表格行"的识别会在这里断掉，一张跨页表被当成两张。

```java
private static final int TABLE_GAP_TOLERANCE = 3;
```

`tableBlockEnd()` 的策略是：表格块识别过程中**允许中间夹杂最多 3 行非表格行**，但一旦遇到标题标记（`#`）、代码围栏，或者连续 3 行非表格行，就立即终止。这样跨页表格被完整识别，而不会把后面真正的正文吞进来。

### 2.3 行内元素：占位符掩码，切完还原

图片语法、链接、行内代码、HTML 标签、引用式链接定义这些**行内元素**，如果参与切分决策，很容易被切断：

```java
private static final String PLACEHOLDER_PREFIX = "{{MD_";
private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{MD_\\d+_\\d+}}");
```

做法是三阶段：切分前把受保护内容替换成唯一占位符（带独立序号，避免冲突）→ 执行分段 → 切分后统一还原。覆盖 `recursive`、`smartSplit`、`splitContentPreserveTable` 全路径。

### 2.4 标题栈：每个分段都带上下文

```java
private static final class HeadingTracker {
    private final String[] stack = new String[6];   // H1~H6
```

切分时维护一个标题层级栈，每个分段都记录它所属的标题路径。这解决的是检索里很典型的一个问题：**孤立的段落没有上下文**。"保修期为 12 个月"这句话，脱离上下文你根本不知道说的是哪个产品。有了标题路径，每个分段都自带"它在哪"的信息。

### 2.5 句子级重叠

超长段落按句子切分时，会回填相邻块的重叠内容（`knowledge.split.overlap-percent`，默认 10%），避免答案正好卡在切分边界上被截断。重叠是在**句子边界**做的，不是按字符硬切——按字符硬切会把一个词劈成两半。

> 一句实话：表格"永不拆分"是个取舍。好处是表头永远不会和内容分家；代价是一张超长表格会作为一个完整分段，如果它超过了嵌入模型的 token 上限，就只能靠调大模型上下文或人工拆表。这一点项目没有做自动处理。

## 三、嵌入层：给向量补上下文

### 3.1 上下文增强嵌入

```java
/**
 * 组装上下文增强的嵌入输入：{@code 文档名 | 标题路径\n标题+正文}。
 */
private static String buildEmbeddingText(String documentName, String title, String content) {
```

也就是说，**送去向量化的不是裸段落**，而是带文档名和标题路径的完整上下文。同一段文字"保修期为 12 个月"，在 A 产品手册和 B 产品手册里，向量是不同的——这直接提升了区分度。

### 3.2 图文融合向量：图片不再被丢弃

如果嵌入模型支持多模态（模型名含 `-vl-`、`-vision-` 会被自动识别），段落里的图片会一起送进去：

```java
if (supportedContentTypes.contains(ContentType.IMAGE)) {
    String text = segment.text();
    List<Content> contents = new ArrayList<>();
    contents.add(TextContent.from(text));
    for (String imageUrl : extractImageUrls(text)) {
        ImageContent imageContent = toBase64ImageContent(imageUrl);
        if (imageContent != null) contents.add(imageContent);
    }
    inputs.add(EmbeddingInput.from(contents));
}
```

关键在于**图片和它所在段落的文字进了同一条向量**，而不是给图片单独建索引。所以"以文搜图"才成立——那张图和它的说明文字本来就共享一个语义位置。

多模态向量模型内置了阿里云百炼（DashScope）和火山方舟（Ark）两个供应方；模型不支持多模态时自动退化为纯文本向量化，功能不受影响。

### 3.3 批量写入 + 指数退避重试

`processBatchWithRetry()` 分批调用嵌入服务，失败按指数退避重试（`backoff(attempt)`），全部重试失败才抛异常，不会因为一次网络抖动让整批数据索引失败。

## 四、检索层：六层保障把召回质量堆起来

这是决定"答得准不准"的核心。MaxKB4j 在这一层的做法是**多层叠加**，每一层解决一个具体问题。

### 4.1 第一层：段落路 + 问题路双路召回

这是我认为最有效的一招：**给每个段落自动生成"用户可能怎么问"，把这些问题也向量化入库**。

`ProblemGenerateAssistant` 的提示词要求很明确：生成 n 个用于检索的问题、必须与原文同语言、每行一个、不加编号。

为什么有用？因为用户提问的措辞和文档的写法往往不一致。文档里写"本产品提供 12 个月质保服务"，用户问"坏了能保修多久"。段落文本和问题的向量语义更接近，**问题路相当于给每个段落加了一组"语义入口"**。

`SearchOrchestrator` 负责把两路合起来：段落路直接命中，问题路命中后经 `problem_paragraph` 映射表还原成段落，分值沿用命中问题的相似度（同一问题多条命中取最高分）。

### 4.2 第二层：3 倍召回超采样

```java
@Value("${knowledge.search.recall-multiplier:3}")
private int recallMultiplier = 3;
```

向底层 store 请求时按 `topK × 3` 多取候选，合并去重后再截断回 topK。注释里写清了原因，避免两类过早截断造成的漏召回：

1. store 层 minScore 过滤发生在 topK 截断之后，导致有效结果不足 topK；
2. 段落路与问题路各自截断后才合并，交叉去重吃掉候选。

**"先多取、再合并、最后截断"是召回率的基本功**，但很多实现会在每一层都截一次。

### 4.3 第三层：向量 + 全文混合检索，RRF 名次融合

向量检索擅长语义相近，全文检索擅长精确关键词（型号、故障码、专有名词），两路各有所长。融合时有个坑：**分数量纲不可比**——向量路是归一化余弦相似度，全文路是 MongoDB 的 textScore（由 BM25 加权累加得到，没有理论上界），直接加权相加，调权重基本靠玄学。

`CompositeStoreImpl` 的解法是 **RRF（Reciprocal Rank Fusion，倒数名次融合）**：不看分数，只看名次。

```java
private static final int RRF_K = 60;   // 平滑常数，业界惯例

// 两路异步并行检索
CompletableFuture<List<TextChunkVO>> vectorFuture = safeSearchAsync(vectorStore, request, sourceType, "vector");
CompletableFuture<List<TextChunkVO>> fullTextFuture = safeSearchAsync(fullTextStore, request, sourceType, "fullText");
return mergeByRrf(vectorFuture.join(), fullTextFuture.join(), request.getTopK());

// 单路命中按名次累计 RRF 分
acc[0] += 1.0 / (RRF_K + i + 1);
```

RRF 的三个好处：不需要归一化（只依赖名次）；**两路同时命中的段落天然获得加成**（两次累加），而这恰好是"语义相近且字面匹配"的高置信结果；没有需要调的超参。

另外，任意一路检索异常会被降级为空列表，另一路结果仍然返回——**单路故障不会让整个检索不可用**。

### 4.4 第四层：多轮对话改写 + 并行召回

多轮对话里的"它"、"那个"指代，会让检索失效。`ResetProblemStep` 会结合上下文把问题改写补全（`paddingProblemText`），然后 `SearchDatasetStep` **原文和改写版本并行召回**，同一段落保留最高相似度：

```java
List<CompletableFuture<List<ParagraphRagVO>>> futureList = new ArrayList<>();
futureList.add(CompletableFuture.supplyAsync(...));   // 原文
futureList.add(CompletableFuture.supplyAsync(...));   // 改写后的问题
```

原问题保留了用户的原始措辞，改写版本补全了上下文，两者互补。

### 4.5 第五层：Reranker 精排 + 再次超采样

如果知识库开了 Rerank，`SearchDatasetStep` 会按 `topN × 3` 召回候选交给 `RerankStep` 精排：

```java
// rerank 开启时召回超采样：多取候选留给 RerankStep 精排截断
return rerankEnabled && topN != Integer.MAX_VALUE ? topN * RERANK_RECALL_MULTIPLIER : topN;
```

理由和 4.2 一样：**粗排的名次不能决定精排的候选池**，否则 Rerank 模型再强也救不回被挡在门外的段落。

### 4.6 第六层：去重排序策略

两路（甚至四路）召回必然有重复。`dedupAndRank()` 的排序规则是：**按最高分降序，同分时按累计总分降序**。

```java
// 1) 按 sourceId 聚合出单条最高分 score 与累计总分 totalScore；
// 2) 按 score 降序排序，同分时按 totalScore 降序（多路/多次命中的段落优先）；
```

也就是说，**被多条路径同时召回的段落，在同分时优先入选**——这正是"多路印证"的价值。

## 五、注入层：让答案可溯源

检索到段落之后，怎么喂给大模型也有讲究。`RagContentInjector` 的做法是：

- 命中内容序列化为**带引用编号的紧凑 JSON**（比长文本省 token）；
- 按文档分组、组内按 `position` 升序排列——**同文档的相邻段落自然拼在一起**，大模型看到的上下文是连贯的；
- 每条分配全局递增的 id，供答案引用；
- **预算级截断**：`maxCharNumber` 预算不够时先保标题、再裁正文，超出部分不注入。

Prompt 里明确要求两件事：答案中在对应陈述旁标注引用编号 `[1] [2]`；知识库内容里的图片 URL 必须以 `![](...)` 格式原样输出。

这两条合起来的效果是：**回答里的每句话都能对应回原文段落，文档里的图能被直接渲染在答案里**。对企业场景来说，"可溯源"往往比"答得漂亮"重要得多。

## 六、5 分钟跑起来

只需要 Docker 和 Docker Compose v2：

```bash
# 可选：在项目根目录创建 .env 指定初始管理员密码
# SYSTEM_DEFAULT_PASSWORD=your_password_here

docker compose up -d
docker compose ps
```

访问 `http://localhost:8080/admin/login`，账号 `admin`，密码是 `.env` 里设置的值。首次启动自动初始化数据库（Flyway 管理迁移），JWT 密钥自动生成并持久化，不用手动配。镜像全部来自阿里云仓库，国内拉取无需额外加速。

不想部署可以直接试在线 Demo：http://43.143.235.194:8080/ ，账号 `demo` / 密码 `demo@123456`（普通用户权限）。

## 七、诚实说边界

写技术文章不把限制说清楚就是耍流氓，下面这些是真实的取舍：

- **Word 单元格内的嵌套表格会被跳过**；粗体/斜体等视觉样式不保留，只保留语义结构；
- **OCR 只在整份 PDF 全部是扫描页时触发**。混合扫描的 PDF 走 OpenDataLoader，扫描页的内容会缺失；
- **表格永不拆分**，超长表格会作为一个分段，可能超出嵌入模型的 token 上限；
- **图文融合检索依赖多模态向量模型**（百炼 / 方舟）。用纯文本嵌入模型时，图片只会被保留在文本里，不会进入向量；
- **表格跨页容忍度是 3 行**，超过 3 行非表格行的跨页表格仍会被拆开；
- 项目还没有**系统性的检索效果评估体系**（Recall@k / MRR / nDCG 基线），目前的效果改进靠真实场景验证。仓库 `docs/` 目录下有一份《MaxKB4j RAG 效果提升优化方案》，把后续的子块化、MMR 去重、邻块扩展、语义分段等优化项和预期收益都列清楚了，感兴趣的可以一起参与。

## 八、适合谁

- 要把**技术手册、产品资料、合同、标书**这类图文表格密集的文档做成知识库的团队；
- 以 Java 为核心技术栈，希望 AI 能力融进现有 Spring 体系而不是旁边再起一套 Python 服务的团队；
- 需要**私有化部署**、数据不出内网的企业（OCR 是本地推理，文档解析全在本地）；
- 被"表格被切碎、图片丢失、型号召回不到"这类问题困扰的 RAG 开发者。

## 九、写在最后

项目地址：

- Gitee（主仓库）：https://gitee.com/taisan/MaxKB4j
- GitHub：https://github.com/taishan666/MaxKB4j

后端采用 GPLv3 开源（Web 控制台前端是 open-core 商业许可，以预构建产物分发）。项目由个人开发者维护，没有公司背书也没有融资。如果它正好解决了你的问题，欢迎去 Gitee 点个 Star；遇到问题或想要的功能直接开 Issue，PR 也欢迎（提交到 dev 分支）。

---

**如果你在做 RAG，欢迎在评论区聊聊：你们踩过最狠的一个坑是出在解析、分段，还是检索？** 我会把自己踩过的坑尽量回复出来。
