# AI Debate

基于 Spring Boot、LangChain4j 与 Vue 3 实现的多智能体 AI 辩论平台。系统围绕用户输入的辩题创建正方和反方智能体，通过流式事件展示多轮交锋，并支持投票与辩论记录持久化。

## 项目亮点

- 多智能体协作：正方、反方智能体按轮次生成论点并相互回应
- 流式交互：后端通过 SSE 持续推送辩论阶段、文本和状态事件
- RAG 增强：加载论证框架、辩论技巧和逻辑谬误资料辅助生成
- 输入安全：使用 DFA、文本归一化和拼音变体处理过滤敏感内容
- 结果持久化：保存辩题、双方总结、投票结果及创建时间
- 前后端分离：Vue 3 + Vite 前端，Spring Boot REST/SSE 后端

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 3.5、LangChain4j、Reactor |
| AI | 通义千问 Chat/Embedding Model、RAG、MCP |
| 数据 | MySQL 8、MyBatis |
| 前端 | Vue 3、Vite 5 |
| 安全 | DFA 敏感词匹配、OpenCC、拼音变体处理 |

## 系统流程

```text
用户提交辩题
    → 输入规范化与敏感内容检查
    → 创建正方/反方智能体
    → 检索辩论知识资料
    → 多轮流式辩论
    → 用户投票
    → 保存辩论记录
```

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

