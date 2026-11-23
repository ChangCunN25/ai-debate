# AI Debate

基于 Spring Boot、LangChain4j 与 Vue 3 实现的多智能体 AI 辩论平台。系统围绕用户输入的辩题创建正方和反方智能体，通过流式事件展示多轮交锋，并支持投票与辩论记录持久化。

## 项目亮点

- 多智能体协作：正方、反方智能体按轮次生成论点并相互回应
- 记忆隔离：使用完整 UUID 与角色后缀构造 `MemoryId`，实现“每场辩论、每个角色”独立上下文
- 流式交互：后端通过 SSE 持续推送辩论阶段、文本和状态事件
- RAG 增强：加载论证框架、辩论技巧和逻辑谬误资料辅助生成
- 输入安全：使用 DFA、文本归一化和拼音变体处理过滤敏感内容
- 资源治理：使用 Caffeine 自动清理会话记忆和待投票结果，并通过有界线程池限制并发任务
- 结果持久化：保存辩题、双方总结、投票结果及创建时间
- 前后端分离：Vue 3 + Vite 前端，Spring Boot REST/SSE 后端

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、LangChain4j、Reactor、Caffeine |
| AI | 通义千问 Chat/Embedding Model、RAG、MCP |
| 数据 | MySQL 8、MyBatis |
| 前端 | Vue 3、Vite 5 |
| 安全 | DFA 敏感词匹配、OpenCC、拼音变体处理 |

## 系统流程

```text
用户提交辩题
    → 输入规范化与敏感内容检查
    → 生成完整 UUID 辩论标识
    → 为正方/反方创建独立 MemoryId
    → 检索辩论知识资料
    → 有界线程池执行多轮流式辩论
    → 归纳双方观点并释放 ChatMemory
    → 用户投票
    → 保存辩论记录
```

## 核心功能实现

### 1. 双智能体辩论编排

- `DebateAgentFactory` 创建正方、反方两个 LangChain4j Agent，并分别加载角色 Prompt。
- `DebateOrchestrator` 按“正方发言 → 反方发言”的顺序执行最多三轮辩论。
- 每轮把对方上一轮发言显式拼入当前提示词，使双方能够反驳，但不会共享整份角色记忆。
- 辩论完成后使用非流式模型归纳双方核心观点，等待用户投票后写入 MySQL。

### 2. 会话记忆隔离

一次辩论使用完整 UUID 作为 `debateId`，两个角色的记忆键分别为：

```text
{debateId}-pro    正方记忆
{debateId}-con    反方记忆
```

`@MemoryId` 将当前角色的键传给 LangChain4j，`DebateMemoryStore` 再通过 Caffeine 获取或创建 `MessageWindowChatMemory`。因此：

- 同一角色的后续轮次能够看到自己的历史发言；
- 同一场辩论的正方、反方使用不同对象；
- 不同辩论使用不同 UUID，不会复用上下文；
- 每个角色最多保留 10 条消息，避免单场上下文无限增长；
- 辩论结束后立即删除本场两份记忆，异常情况下也会在 `finally` 中清理；
- 如果异常中断未完成清理，Caffeine 仍会按 30 分钟 TTL 和最大容量兜底回收。

这里的隔离粒度是“辩论 + 角色”，不是登录用户。当前项目没有账号体系；如果以后增加多用户登录，可把用户 ID 加入 `MemoryId` 和历史记录查询条件。

### 3. SSE 流式输出

- 每场辩论创建一个单订阅 `Sinks.Many`，可在前端订阅前暂存少量事件。
- 模型 Token 经 Reactor `Flux` 消费后，按照标点或长度分段推送给前端。
- 正常完成、异常或前端取消连接时都会结束 SSE 并删除对应 Sink，防止连接对象长期滞留。

### 4. RAG、MCP 与输入安全

- RAG 检索本地论证框架、辩论技巧和逻辑谬误资料，增强论证结构。
- MCP 为 Agent 提供 Web Search 工具，在需要时补充实时资料。
- 输入先经过简繁转换、噪声清洗、拼音变体和 DFA 敏感词匹配，再进入 LangChain4j Guardrail。

## 本次优化说明

| 原问题 | 优化实现 | 效果 |
| --- | --- | --- |
| UUID 只取前 8 位 | 使用完整 UUID | 降低长期运行时 ID 碰撞和串记忆风险 |
| `ConcurrentHashMap` 中的记忆只增不删 | 封装 `DebateMemoryStore`，结束时主动清理并配置 TTL/容量上限 | 防止 JVM 内存持续增长 |
| 未投票结果永久暂存 | 使用 Caffeine 设置 30 分钟写入过期、最大 1000 场 | 自动清理放弃投票的数据 |
| 使用公共 `ForkJoinPool` | 配置 Spring `ThreadPoolTaskExecutor`，核心 2、最大 8、队列 50 | 隔离模型任务并限制并发堆积 |
| SSE 完成后不主动关闭 | 在辩论完成或异常后发送完成信号，使用 `doFinally` 回收 Sink | 避免无效长连接和对象残留 |
| 数据库失败时待投票数据已被删除 | 入库失败时将待投票结果放回缓存 | 支持用户重新投票提交 |

以上优化全部在 JVM 进程内完成，本地不需要安装 Redis、Nacos 或消息队列。若以后部署多个后端实例，再将记忆和待投票状态迁移到 Redis，并为 SSE 配置粘性会话或消息转发。

## 目录结构

```text
ai-debate/
├── frontend/                         # Vue 3 前端
├── src/main/java/org/example/aihelper/
│   ├── debate/agent/                 # 辩论智能体
│   ├── debate/orchestrator/          # 辩论流程编排与 SSE 事件
│   ├── debate/controller/            # HTTP 接口
│   ├── rag/                          # RAG 配置
│   ├── sensitive/                    # 敏感内容过滤
│   └── guardrail/                    # 模型输入防护
└── src/main/resources/
    ├── debate-prompt/                # 正反方提示词
    ├── docs/                         # RAG 知识资料
    ├── sensitive-words/              # 敏感词词典
    └── sql/schema.sql                # 数据库表结构
```

## 本地运行

### 1. 环境要求

- JDK 21
- MySQL 8
- Node.js 18+

### 2. 配置环境变量

复制示例文件：

```powershell
Copy-Item .env.example .env
```

编辑 `.env`，填写数据库密码和模型 API Key。`.env` 已被 Git 忽略，不要将真实密钥提交到仓库。

记忆 TTL、缓存容量和线程池参数均为可选配置，不填写时使用以下默认值：

```properties
DEBATE_MEMORY_MAX_SIZE=2000
DEBATE_MEMORY_TTL_MINUTES=30
DEBATE_PENDING_MAX_SIZE=1000
DEBATE_PENDING_TTL_MINUTES=30
DEBATE_ASYNC_CORE_SIZE=2
DEBATE_ASYNC_MAX_SIZE=8
DEBATE_ASYNC_QUEUE_CAPACITY=50
```

### 3. 启动后端

先启动 MySQL，然后在项目根目录执行：

```powershell
.\mvnw.cmd spring-boot:run
```

后端地址为 `http://localhost:8081/api`。应用启动时会通过 `schema.sql` 初始化数据表。

### 4. 启动前端

```powershell
cd frontend
npm install
npm run dev
```

浏览器访问 `http://localhost:5173`。Vite 会将 `/api` 请求代理到后端。

## 核心接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| POST | `/api/debate/start` | 创建辩论并返回 SSE 流 |
| POST | `/api/debate/{tempId}/vote` | 为正方或反方投票 |
| GET | `/api/debate/list` | 查询历史辩论记录 |

## 安全说明

- 仓库只提供 `.env.example`，不包含可用密钥
- 公开部署时应限制 CORS 来源，并通过 HTTPS 提供服务
- 示例项目仅用于学习和作品展示，生产使用前还需补充鉴权、限流和审计

## 验证命令

后端使用 JDK 21：

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn test
```

前端：

```powershell
cd frontend
npm run build
```
