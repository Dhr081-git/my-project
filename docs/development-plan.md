# JChatMind 开发执行计划（Meeting Agent MVP）

## 1. 目标与约束

本计划严格遵循：

- `docs/meeting-agent-mvp/01-requirements.md`
- `docs/meeting-agent-mvp/02-tech-selection.md`

核心原则：

1. 小步提交：每次只完成一个可验证子目标。
2. 稳定优先：先打通链路，再增强能力。
3. 可追踪：每一步都记录完成项、待办项、风险项。
4. 可替换：ASR / LLM / 邮件 / 文件存储统一接口化。

## 2. 迭代节奏（建议）

### Sprint 1：骨架稳定（当前）

- [ ] 接口与DTO对齐需求文档
- [ ] 状态流转与错误码统一
- [ ] PostgreSQL 持久化与Mapper稳定
- [ ] 开发日志与规范体系落地

**验收标准**：
- 4个核心接口可用：上传、触发生成、历史查询、邮件发送
- 编译通过，关键参数校验生效
- 开发日志完整可追踪

### Sprint 2：核心能力接入

- [ ] ASR Provider（云API主方案）
- [ ] DeepSeek纪要生成
- [ ] 失败重试与超时控制

**验收标准**：
- 真正完成“录音->转写->纪要生成”
- 失败可见、可重试

### Sprint 3：检索与可观测性

- [x] Embedding 入库（pgvector）基础数据模型（meeting_segment）
- [x] 会议分段与向量索引查询
- [x] 事件日志完善（任务级追踪）

**验收标准**：
- 可基于分段向量做相似检索
- 单任务全流程可回溯

## 3. 任务切分规范

每个开发任务必须满足：

1. 单任务开发时长控制在 0.5~2 小时。
2. 每个任务必须有明确输入/输出。
3. 每个任务必须带“验证动作”（编译、接口自测、SQL验证之一）。

任务模板：

- 任务名：
- 输入：
- 输出：
- 变更文件：
- 验证方法：
- 风险与回滚：

## 4. 状态机基线（MVP）

- `UPLOADED`
- `TRANSCRIBING`
- `TRANSCRIBED`
- `GENERATING_SUMMARY`
- `PENDING_EDIT`
- `PENDING_SEND`
- `SENT`
- `FAILED`

状态约束：

1. 上传成功后进入 `UPLOADED`。
2. 触发生成后依次进入 `TRANSCRIBING` -> `TRANSCRIBED` -> `GENERATING_SUMMARY` -> `PENDING_EDIT`。
3. 编辑完成进入 `PENDING_SEND`。
4. 邮件发送成功进入 `SENT`，失败进入 `FAILED` 或保留 `PENDING_SEND` 并记录失败原因（根据业务策略选择）。

## 5. 本周执行顺序（当前建议）

1. 完善文档与日志体系（已开始）
2. 补充统一异常码、状态机校验
3. 将“模拟转写/模拟纪要”替换为Provider接口
4. 接入真实Provider实现并加超时重试
5. 增补基础集成测试

