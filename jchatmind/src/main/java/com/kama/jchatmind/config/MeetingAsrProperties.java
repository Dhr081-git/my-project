package com.kama.jchatmind.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "meeting.asr")
public class MeetingAsrProperties {

    /**
     * 是否启用真实 ASR HTTP Provider。
     * false: 使用 MockMeetingAsrProvider
     * true: 使用 HttpMeetingAsrProvider
     */
    private boolean enabled = false;

    /**
     * ASR 提供器类型。
     * http: 调用通用 HTTP ASR 服务
     * tencent: 调用腾讯云 ASR 文件识别
     */
    private String provider = "http";

    /**
     * HTTP ASR 服务地址。
     */
    private String endpoint;

    /**
     * 调用超时时间（毫秒）。
     */
    private int timeoutMillis = 15000;

    /**
     * 可选请求头。
     */
    private Map<String, String> headers = new HashMap<>();

    /**
     * 返回 JSON 中转写文本字段路径（dot path）。
     * 示例：data.transcript
     */
    private String transcriptJsonPath = "data.transcript";

    /**
     * 最大重试次数（不含首次调用）。
     */
    private int maxRetries = 2;

    /**
     * 初始退避时间（毫秒）。
     */
    private long initialBackoffMillis = 1000L;

    /**
     * 最大退避时间（毫秒）。
     */
    private long maxBackoffMillis = 8000L;

    /**
     * 退避倍数。
     */
    private double backoffMultiplier = 2.0;

    /**
     * 腾讯云鉴权 SecretId。
     */
    private String tencentSecretId;

    /**
     * 腾讯云鉴权 SecretKey。
     */
    private String tencentSecretKey;

    /**
     * 腾讯云地域，如 ap-guangzhou。
     */
    private String tencentRegion = "ap-guangzhou";

    /**
     * 腾讯云引擎模型，如 16k_zh。
     */
    private String tencentEngineModelType = "16k_zh";

    /**
     * 腾讯云音频来源：0=公网URL，1=音频数据(base64，<=5MB)。
     */
    private int tencentSourceType = 1;

    /**
     * 腾讯云识别声道数，16k 一般填 1。
     */
    private int tencentChannelNum = 1;

    /**
     * 腾讯云识别结果样式，0=基础识别结果。
     */
    private int tencentResTextFormat = 0;

    /**
     * 腾讯云音频 URL 前缀（sourceType=0 时必填，需公网可访问），如 https://cdn.example.com/meetings。
     */
    private String tencentAudioBaseUrl;

    /**
     * 腾讯云任务轮询间隔（毫秒）。
     */
    private long tencentPollIntervalMillis = 2000L;

    /**
     * 腾讯云任务轮询超时时间（毫秒）。
     */
    private long tencentPollTimeoutMillis = 300000L;
}
