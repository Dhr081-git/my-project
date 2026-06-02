# JChatMind 开发标准（Meeting Agent MVP）

## 1. 代码规范

1. Java 版本：17+
2. Spring Boot：3.x
3. 按现有项目结构组织：controller / service / mapper / model
4. 严禁在Controller内写复杂业务逻辑，业务必须下沉到Service
5. 所有外部调用必须走接口抽象层（ASR/LLM/Email/FileStorage）

## 2. 接口规范

1. RESTful 风格，统一前缀：`/api/meeting-tasks`
2. 统一响应结构：`code` / `message` / `data`
3. 必须有参数校验（Validation）
4. 错误返回必须包含可读错误信息 + 任务ID（如适用）

## 3. 数据库规范（PostgreSQL）

1. 表字段命名：snake_case
2. 主键：`bigserial` 或应用层雪花ID（二选一，当前默认bigserial）
3. 时间字段统一：`created_at` / `updated_at`
4. 逻辑删除统一：`is_deleted boolean`
5. JSON结构统一用 `jsonb`
6. embedding 统一用 pgvector：`vector(1536)`（维度跟模型一致）

## 4. 异步与可靠性规范

1. 上传与生成流程采用异步，不阻塞主请求线程
2. 外部调用必须配置超时
3. 外部调用失败必须记录：错误码、错误信息、发生时间
4. 邮件发送支持失败重试（MVP可先手动重试）

## 5. 安全规范

1. SMTP/API密钥仅允许环境变量或配置中心注入
2. 上传文件必须校验类型与大小（mp3/wav/m4a <= 200MB）
3. 日志中禁止打印密钥、token、完整敏感配置

## 6. 日志与追踪规范

1. 每个会议任务必须有 `task_id`
2. 关键流程必须写事件日志：上传、转写开始/结束、纪要生成开始/结束、发送邮件
3. 错误日志必须可按 `task_id` 检索

## 7. 开发提交流程

每次提交前必须执行：

1. 编译通过
2. 最近改动文件无明显lint错误
3. 更新 `dev-logs/YYYY-MM-DD.md`：完成项、待办项、风险项

