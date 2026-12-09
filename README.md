# 知拾 · 笔记复习助手

基于 **Spring Boot 4 + Spring AI 2 + MyBatis-Plus + Sa-Token + Vue 3** 的轻量级笔记复习助手课程项目。

## 技术栈

- **后端**：Java 21、Spring Boot 4.2.0 (`spring-boot-starter-webmvc`)、MyBatis-Plus 3.5.19 (`mybatis-plus-spring-boot4-starter`)、Sa-Token 1.46.0 (`sa-token-spring-boot4-starter`)、Spring AI 2.1.0 (`spring-ai-starter-model-openai`)、MySQL 8
- **前端**：Vue 3 + Vite + Tailwind CSS v4 + shadcn-vue + marked
- **数据库**：`notes_assistant`（`sys_user`、`note` 两张核心表）

## 后端三层架构与极简数据模型

```text
src/main/java/com/ska1lab/notes
├── common/         # Result 统一响应包装、GlobalExceptionHandler 全局异常
├── config/         # WebConfig (SaInterceptor + CORS)、DataInitializer 演示数据初始化
├── entity/         # User (sys_user)、Note (note，贯穿 Mapper -> Service -> Controller)
├── dto/            # AuthDto、NoteDto、AiDto 请求与流式事件模型
├── mapper/         # UserMapper、NoteMapper (MyBatis-Plus BaseMapper)
├── service/        # AuthService、NoteService、MarkdownService、NoteTools (@Tool)、AiAssistantService
└── controller/     # AuthController、NoteController、AiController
```

## 核心功能

1. **Sa-Token 登录注册**：支持用户注册、登录、退出登录与接口级 Token 鉴权（内置演示账号 `demo` / `123456`）。
2. **笔记增删改查与复习追踪**：创建、编辑、删除、按关键词/分类/掌握状态筛选，支持 `MarkdownService` 纯文本提取、大纲提取与复习打卡。
3. **AI 复习助手（OpenAI 兼容接口 + SSE 流式 + Function Calling）**：
   - 前端支持选定笔记或**划词选定片段**发送给 AI 聊天框进行流式答疑；
   - 支持一键总结笔记并通过 `@Tool` (`saveNoteSummary`) 自动回写摘要到数据库；
   - 支持在对话中触发 `listMyNotes`、`searchMyNotes`、`getNoteDetail`、`markNoteMastered`、`createStudyNote` 等 Function Calling 工具。

## 本地运行

### 1. 启动后端（已打包静态前端，直接访问 http://localhost:8080）

```bash
.\mvnw.cmd spring-boot:run
```

### 2. 前端开发模式（热更新，端口 5173 代理 `/api` 到 8080）

```bash
cd frontend
npm install
npm run dev
```

重新构建前端并合入 Spring Boot `static/` 目录：

```bash
cd frontend
npm run build:combined
```
