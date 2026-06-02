# Sprint 2 子任务 2/3：HTTP ASR 契约、联调与重试策略

本文档定义 `HttpMeetingAsrProvider` 的最小请求/响应契约，包含本地联调入口，以及失败重试与超时控制规则。

## 1. 请求契约

- 方法：`POST`
- Content-Type：`application/json`
- Endpoint：由 `meeting.asr.endpoint` 配置
- Header：由 `meeting.asr.headers` 透传

请求体字段：

| 字段 | 类型 | 说明 |
|---|---|---|
| `taskId` | string | 会议任务 ID |
| `title` | string | 会议标题 |
| `audioFilePath` | string | 服务端可访问的音频文件路径 |
| `audioFormat` | string | 音频格式，如 `mp3/wav/m4a` |

请求示例：

```json
{
  "taskId": "9f7a1f6d-8299-4a40-b8f3-180341f26d85",
  "title": "周会-产品评审",
  "audioFilePath": "data/meetings/9f7a1f6d-8299-4a40-b8f3-180341f26d85/audio.m4a",
  "audioFormat": "m4a"
}
```

## 2. 响应契约

`HttpMeetingAsrProvider` 会从响应 JSON 中按 `meeting.asr.transcript-json-path` 提取转写文本。

默认路径：`data.transcript`

因此默认推荐响应结构：

```json
{
  "code": 0,
  "message": "ok",
  "requestId": "xxx",
  "data": {
    "transcript": "这是完整的转写文本"
  }
}
```

只要目标路径可以提取到非空字符串即可；其他字段不强制。

## 3. 配置示例

在 `application.yaml` 中启用 HTTP ASR：

```yaml
meeting:
  asr:
    enabled: true
    provider: http
    endpoint: "http://localhost:8080/api/dev/mock-asr/transcribe"
    timeout-millis: 15000
    transcript-json-path: "data.transcript"
    max-retries: 2
    initial-backoff-millis: 1000
    max-backoff-millis: 8000
    backoff-multiplier: 2.0
    headers:
      Authorization: "Bearer your-token"
      X-Provider: "mock"
```

## 4. 本地联调入口

已提供开发用 Mock ASR 接口：

- 成功：`POST /api/dev/mock-asr/transcribe`
- 超时模拟：`POST /api/dev/mock-asr/transcribe/timeout?sleepMillis=20000`
- 失败模拟：`POST /api/dev/mock-asr/transcribe/fail?status=500`

### 4.1 成功联调（推荐先跑）

1. 将 `meeting.asr.enabled` 设为 `true`
2. `meeting.asr.endpoint` 指向成功接口
3. 调用业务接口 `POST /api/meeting-tasks/{taskId}/generate-summary`
4. 预期状态流转：`UPLOADED -> TRANSCRIBING -> TRANSCRIBED -> GENERATING_SUMMARY -> PENDING_EDIT`
5. 预期结果：`transcript_text / generated_summary / edited_summary` 均有值

### 4.2 超时联调

1. `meeting.asr.endpoint` 指向 `/timeout?sleepMillis=20000`
2. `meeting.asr.timeout-millis` 保持 `15000`
3. 调用生成纪要接口
4. 预期：触发超时异常并走失败处理（任务状态 `FAILED`，记录失败原因）

### 4.3 失败联调

1. `meeting.asr.endpoint` 指向 `/fail?status=500`
2. 调用生成纪要接口
3. 预期：非 2xx 响应被识别为 ASR 调用失败并进入 `FAILED`

## 5. 腾讯云文件识别接入

项目已内置 `TencentMeetingAsrProvider`，可直接走腾讯云“语音识别文件相关接口”（CreateRecTask + DescribeTaskStatus）。

### 5.1 配置方式

```yaml
meeting:
  asr:
    enabled: true
    provider: tencent
    timeout-millis: 15000
    max-retries: 2
    initial-backoff-millis: 1000
    max-backoff-millis: 8000
    backoff-multiplier: 2.0

    tencent-secret-id: "${TENCENT_SECRET_ID}"
    tencent-secret-key: "${TENCENT_SECRET_KEY}"
    tencent-region: "ap-guangzhou"
    tencent-engine-model-type: "16k_zh"
    tencent-source-type: 1
    tencent-channel-num: 1
    tencent-res-text-format: 0
    tencent-audio-base-url: "https://your-public-audio-host/meetings"
    tencent-poll-interval-millis: 2000
    tencent-poll-timeout-millis: 300000
```

### 5.2 参数说明

- `provider=tencent`：启用腾讯云 ASR Provider
- `tencent-secret-id` / `tencent-secret-key`：腾讯云 API 密钥
- `tencent-region`：地域，例如 `ap-guangzhou`
- `tencent-engine-model-type`：识别引擎，例如 `16k_zh`
- `tencent-source-type`：音频来源
  - `0`：URL 识别（需要 `tencent-audio-base-url`）
  - `1`：音频数据识别（SDK 读取本地文件并 base64 上传，限制 <=5MB）
- `tencent-channel-num`：声道数，16k 一般填 `1`
- `tencent-res-text-format`：识别结果样式，默认 `0`
- `tencent-audio-base-url`：`source-type=0` 时必填
  - 系统保存的是相对路径（`{taskId}/{filename}`）
  - 最终会拼成：`{tencent-audio-base-url}/{taskId}/{filename}` 给腾讯云
- `tencent-poll-interval-millis`：轮询间隔
- `tencent-poll-timeout-millis`：单次任务轮询超时

### 5.3 重要前置条件

- 当 `tencent-source-type=1` 时：
  - 不需要公网 URL
  - 但单文件必须 <= 5MB（腾讯云接口限制）
- 当 `tencent-source-type=0` 时：
  - 必须保证音频 URL 可公网访问（建议 COS）

## 6. 失败重试与幂等控制（Sprint 2 子任务 3）

### 6.1 重试触发条件

仅对可重试错误触发重试：

- 网络异常/超时（`ResourceAccessException`）
- HTTP `5xx` 错误
- 其他未知运行时异常（默认按可重试处理）

不会重试的错误：

- HTTP `4xx` 错误
- endpoint 未配置
- 响应为空
- `transcript-json-path` 路径提取失败或结果为空
- 腾讯云明确返回业务失败（如参数错误、任务失败）

### 6.2 最大重试次数

- 配置项：`meeting.asr.max-retries`
- 含义：在首次调用失败后，最多额外重试 N 次
- 总尝试次数 = `1 + max-retries`

### 6.3 退避策略

指数退避：

- 初始退避：`meeting.asr.initial-backoff-millis`
- 退避倍数：`meeting.asr.backoff-multiplier`
- 上限：`meeting.asr.max-backoff-millis`

示例：`1000ms -> 2000ms -> 4000ms ...`（不超过上限）

### 6.4 幂等控制

当任务状态为以下任一值时，拒绝重复触发生成：

- `TRANSCRIBING`
- `GENERATING_SUMMARY`

返回业务错误，提示“任务正在处理中，请稍后重试”。

## 7. 验收清单（Sprint 2 子任务 2 + 3）

- [x] 可按配置切换 Mock / HTTP ASR Provider
- [x] 支持可配置超时（`timeout-millis`）
- [x] 非 2xx、空响应、路径提取失败可识别并失败返回
- [x] 生成流程具备明确状态流转：`TRANSCRIBING -> TRANSCRIBED -> GENERATING_SUMMARY -> PENDING_EDIT`
- [x] 失败时进入 `FAILED` 且保存 `fail_reason`
- [x] 提供本地可跑联调入口（成功/超时/失败）
- [x] 支持最大重试次数控制（`max-retries`）
- [x] 支持指数退避（`initial-backoff-millis / backoff-multiplier / max-backoff-millis`）
- [x] 实现处理中幂等保护，防止重复触发
- [x] 支持腾讯云文件识别（CreateRecTask + DescribeTaskStatus）

## 8. 注意事项

- 当前调用为同步轮询，适合 MVP；生产可改为异步任务回调。
- 腾讯云文件识别依赖公网可访问音频 URL。
- 若要支持私有音频，建议增加“上传 COS + 临时签名 URL”流程。
