# 会议纪要自动生成 + 邮件发送 Agent（MVP）技术选型建议

## 1. 选型原则

- **优先复用现有技术栈**：Java + Spring Boot
- **优先本地可跑**：便于面试演示，降低外部依赖失败风险
- **供应商可替换**：ASR/LLM/邮件能力接口化
- **成本可控**：默认低成本方案，保留升级路径

---

## 2. 总体推荐架构（MVP）

前端（现有Web UI）
→ Spring Boot 后端（任务编排/API）
→ ASR服务（云API主推，Whisper本地备选）
→ DeepSeek（纪要生成）
→ 邮件服务（SMTP）
→ PostgreSQL（业务数据） + 本地文件系统/对象存储（音频）

---

## 3. Agent 框架选型

### 推荐：Spring AI（主） + 自定义Agent工作流

#### 理由

1. 与 Spring Boot 生态契合，接入成本低
2. 提供统一模型调用抽象，后续替换模型方便
3. MVP阶段工作流简单（转写后摘要、结构化输出），无需引入过重编排框架

#### 实现建议

- 以“服务编排”代替复杂多智能体：
  - `TranscriptionService`
  - `MeetingSummaryAgentService`
  - `EmailDispatchService`
- Prompt模板外置（YAML/数据库）
- 结构化输出采用JSON Schema约束（如摘要、结论、行动项字段）

#### 备选

- LangChain4j：如果你希望更强调“Agent框架”标签，也可选，但与Spring项目融合复杂度略高于Spring AI。

---

## 4. 语音转文字（ASR）选型

你已选择“**主推云API，Whisper做备选**”，推荐如下：

### 主方案：云ASR API（建议优先火山/阿里/腾讯之一）

#### 理由

- 中文识别效果通常更稳
- 开发周期短，适合MVP和面试节奏
- 无需本地GPU

#### 接口设计建议

定义统一接口：

- `AsrProvider.transcribe(filePath, language)`

实现：

- `CloudAsrProvider`（默认）
- `WhisperAsrProvider`（备选）

### 备选方案：Whisper本地部署

#### 优势

- 成本低，可离线
- 不依赖外部ASR稳定性

#### 劣势

- 对部署环境要求更高（CPU慢/GPU更优）
- 需要额外运维脚本

---

## 5. LLM 方案（纪要生成）

### 推荐：DeepSeek API

#### 理由

- 你已明确指定DeepSeek
- 中文理解与总结能力较好
- 成本相对友好

#### 接入策略

- 通过Spring AI或HTTP Client统一封装 `LlmClient`
- Prompt分层：
  1. 系统提示词（纪要风格、结构要求）
  2. 业务提示词（输出字段约束）
  3. 输入内容（转写文本）

#### 输出结构建议（JSON）

- `title`
- `summary`
- `keyPoints[]`
- `actionItems[]`（owner / deadline / task）
- `risks[]`（可选）

---

## 6. 邮件发送方式选型

### 推荐：SMTP（JavaMailSender）

#### 理由

- Spring Boot原生支持，集成快
- MVP先满足“手动发送”足够
- 可使用企业邮箱/QQ邮箱/163邮箱等SMTP服务

#### 实现建议

- `spring-boot-starter-mail`
- 邮件模板引擎可选Thymeleaf（也可先纯文本）
- 配置项走环境变量：
  - SMTP host/port/username/password

#### 后续可扩展

- 接入SendCloud、阿里邮件推送、Amazon SES等API邮件服务

---

## 7. 文件存储选型

### 本地优先（MVP）

#### 推荐

- 本地文件系统目录（如 `./data/uploads`）
- 数据库仅保存文件元数据与路径

#### 理由

- 本地部署最简单
- 面试演示稳定

### 云端备选

- MinIO（自建对象存储）
- 阿里云OSS / 腾讯云COS / AWS S3

#### 建议

抽象 `FileStorageService`：

- `LocalFileStorageService`
- `ObjectStorageService`

---

## 8. 数据库选型

### 推荐：PostgreSQL（优先）

#### 理由

- 你项目已有PostgreSQL/PgVector痕迹，复用成本低
- 稳定、通用、适合结构化业务数据

### 表设计（MVP最小化）

1. `meeting_task`
2. `email_record`
3. （可选）`task_log`

### 是否需要向量库

- MVP不强制需要向量检索
- 若未来做“历史会议知识问答/检索增强”，可复用pgvector能力

---

## 9. 部署方式选型

## 9.1 本地部署（主）

### 推荐方式

- Docker Compose（推荐）
  - app（Spring Boot）
  - postgres
- 或本机直接运行（IDE启动）

### 面试演示建议

- 准备 `.env.example`
- 一条命令启动：`docker compose up -d`
- 提供演示数据（小音频样本）

## 9.2 云部署（补充）

### 方案A：轻量云主机（性价比高）

- 一台2C4G云主机
- Docker Compose部署全套
- Nginx反向代理 + HTTPS

### 方案B：容器平台

- 阿里云ACK / 腾讯云TKE / AWS ECS
- 适合后续扩展，不建议MVP首选

---

## 10. 推荐技术清单（可直接落地）

### 后端

- Java 17+
- Spring Boot 3.x
- Spring Web
- Spring Validation
- Spring Data JPA 或 MyBatis-Plus（按现有项目保持一致）
- Spring Boot Starter Mail
- Spring AI（调用DeepSeek）或自定义HTTP Client

### 基础设施

- PostgreSQL 14+
- 本地文件系统存储
- Redis（可选，用于任务状态缓存）

### 异步任务

- Spring `@Async` + 线程池（MVP可用）
- 后续可升级为消息队列（RabbitMQ/Kafka）

### 前端/UI

- 复用现有项目技术栈与页面结构
- 保持简洁流程页：上传/处理状态/编辑/发送

---

## 11. 关键技术取舍说明

1. **为什么先不用复杂多Agent框架**
  - MVP重点是业务闭环和稳定演示，不是研究型Agent系统
  - 单Agent + 服务编排已经满足“自动整理纪要”目标
2. **为什么先手动邮件发送**
  - 能规避误发风险
  - 方便面试时解释“人机协同、可审阅”
3. **为什么本地文件存储优先**
  - 极大降低部署难度
  - 后续迁移对象存储改动可控（通过接口抽象）

---

## 12. 风险与应对

### 风险1：ASR效果波动

- 应对：保留原始转写文本可编辑；支持重试；可切换Whisper备选

### 风险2：长文本超出模型上下文

- 应对：分段摘要 + 二次汇总

### 风险3：邮件发送失败

- 应对：重试机制、失败状态记录、提示用户重发

### 风险4：外部API成本上升

- 应对：配置限流、按任务计费统计、可替换供应商

---

## 13. 分阶段演进路线

### Phase 1（当前MVP）

- 上传录音
- 云ASR转写
- DeepSeek纪要生成
- 人工编辑
- 手动邮件发送

### Phase 2

- 自动发送邮件（可配置开关）
- 收件人分组与模板
- 任务失败自动重试

### Phase 3

- 实时会议转写
- 历史纪要检索与问答（RAG + pgvector）
- 多用户账号体系

---

## 14. 最终推荐结论（面试友好版）

如果目标是“**最短时间交付可演示、可扩展、技术合理的MVP**”，推荐组合为：

- **Agent层**：Spring AI + 自定义服务编排（单Agent）
- **ASR**：云API主方案 + Whisper本地备选
- **LLM**：DeepSeek
- **邮件**：SMTP（JavaMailSender）
- **存储**：本地文件系统（后续可切对象存储）
- **数据库**：PostgreSQL
- **部署**：本地Docker Compose优先，云主机Compose为第一云方案

该组合能在面试中体现：

- 工程化能力（接口抽象、可替换架构）
- AI应用能力（ASR + LLM + Agent工作流）
- 产品思维（人工审核、低风险发送、分期演进）

