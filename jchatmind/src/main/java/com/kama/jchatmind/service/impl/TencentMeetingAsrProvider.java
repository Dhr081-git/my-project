package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.config.MeetingAsrProperties;
import com.kama.jchatmind.exception.AsrProviderException;
import com.kama.jchatmind.model.entity.MeetingTask;
import com.kama.jchatmind.service.MeetingAsrProvider;
import com.tencentcloudapi.asr.v20190614.AsrClient;
import com.tencentcloudapi.asr.v20190614.models.CreateRecTaskRequest;
import com.tencentcloudapi.asr.v20190614.models.CreateRecTaskResponse;
import com.tencentcloudapi.asr.v20190614.models.DescribeTaskStatusRequest;
import com.tencentcloudapi.asr.v20190614.models.DescribeTaskStatusResponse;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

@Component
@ConditionalOnProperty(prefix = "meeting.asr", name = "enabled", havingValue = "true")
@ConditionalOnProperty(prefix = "meeting.asr", name = "provider", havingValue = "tencent")
@RequiredArgsConstructor
@Slf4j
public class TencentMeetingAsrProvider implements MeetingAsrProvider {

    private static final long MAX_BASE64_SOURCE_FILE_SIZE = 5L * 1024 * 1024;

    private final MeetingAsrProperties properties;

    @Value("${meeting.storage.base-path:./data/meetings}")
    private String meetingStorageBasePath;

    @Override
    public String transcribe(MeetingTask task) {
        validateConfig(task);

        AsrClient client = buildClient();
        Long recTaskId = createRecTask(client, task);
        return pollResult(client, recTaskId, task.getId());
    }

    private AsrClient buildClient() {
        Credential credential = new Credential(properties.getTencentSecretId(), properties.getTencentSecretKey());

        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setConnTimeout(Math.max(3, properties.getTimeoutMillis() / 1000));
        httpProfile.setReadTimeout(Math.max(5, properties.getTimeoutMillis() / 1000));
        httpProfile.setReqMethod("POST");
        httpProfile.setEndpoint("asr.tencentcloudapi.com");

        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);

        return new AsrClient(credential, properties.getTencentRegion(), clientProfile);
    }

    private Long createRecTask(AsrClient client, MeetingTask task) {
        CreateRecTaskRequest request = new CreateRecTaskRequest();
        request.setEngineModelType(properties.getTencentEngineModelType());
        request.setChannelNum((long) properties.getTencentChannelNum());
        request.setResTextFormat((long) properties.getTencentResTextFormat());
        request.setSourceType((long) properties.getTencentSourceType());

        if (properties.getTencentSourceType() == 0) {
            request.setUrl(buildAudioUrl(task.getAudioFilePath()));
        } else {
            AudioDataPayload payload = readAudioAsBase64Payload(task.getAudioFilePath());
            request.setData(payload.base64Data());
            request.setDataLen(payload.dataLen());
        }

        try {
            CreateRecTaskResponse response = client.CreateRecTask(request);
            if (response.getData() == null || response.getData().getTaskId() == null || response.getData().getTaskId() <= 0) {
                throw new AsrProviderException("腾讯云 ASR 创建任务失败：未返回有效 TaskId", false);
            }
            return response.getData().getTaskId();
        } catch (TencentCloudSDKException e) {
            throw new AsrProviderException(buildSdkErrorMessage("腾讯云 ASR 创建任务失败", e), isRetryable(e), e);
        }
    }

    private String pollResult(AsrClient client, Long recTaskId, String taskId) {
        long timeoutMillis = Math.max(1000L, properties.getTencentPollTimeoutMillis());
        long intervalMillis = Math.max(500L, properties.getTencentPollIntervalMillis());
        long deadline = System.currentTimeMillis() + timeoutMillis;

        while (System.currentTimeMillis() <= deadline) {
            DescribeTaskStatusRequest request = new DescribeTaskStatusRequest();
            request.setTaskId(recTaskId);

            try {
                DescribeTaskStatusResponse response = client.DescribeTaskStatus(request);
                if (response.getData() == null) {
                    throw new AsrProviderException("腾讯云 ASR 查询任务失败：响应缺少 data", true);
                }

                String status = safeLower(response.getData().getStatusStr());
                if ("success".equals(status)) {
                    String transcript = extractTranscript(response);
                    if (transcript == null || transcript.isBlank()) {
                        throw new AsrProviderException("腾讯云 ASR 返回成功但文本为空", false);
                    }
                    return transcript;
                }

                if ("failed".equals(status)) {
                    String message = response.getData().getErrorMsg();
                    throw new AsrProviderException("腾讯云 ASR 任务失败: " + (message == null ? "未知错误" : message), false);
                }
            } catch (TencentCloudSDKException e) {
                throw new AsrProviderException(buildSdkErrorMessage("腾讯云 ASR 查询任务失败", e), isRetryable(e), e);
            }

            sleepPoll(taskId, intervalMillis);
        }

        throw new AsrProviderException("腾讯云 ASR 任务轮询超时", true);
    }

    private String extractTranscript(DescribeTaskStatusResponse response) {
        String result = response.getData().getResult();
        if (result != null && !result.isBlank()) {
            return result;
        }

        if (response.getData().getResultDetail() == null || response.getData().getResultDetail().length == 0) {
            return null;
        }

        StringBuilder builder = new StringBuilder();
        for (var detail : response.getData().getResultDetail()) {
            String sentence = detail.getFinalSentence();
            if (sentence == null || sentence.isBlank()) {
                sentence = detail.getSliceSentence();
            }
            if (sentence != null && !sentence.isBlank()) {
                if (builder.length() > 0) {
                    builder.append('\n');
                }
                builder.append(sentence.trim());
            }
        }
        return builder.length() > 0 ? builder.toString() : null;
    }

    private AudioDataPayload readAudioAsBase64Payload(String relativePath) {
        Path filePath = Path.of(meetingStorageBasePath).resolve(relativePath).normalize();
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new AsrProviderException("腾讯云 ASR 音频文件不存在: " + filePath, false);
        }

        try {
            long fileSize = Files.size(filePath);
            if (fileSize > MAX_BASE64_SOURCE_FILE_SIZE) {
                throw new AsrProviderException("腾讯云 ASR SourceType=1 限制音频文件<=5MB，当前文件大小: " + fileSize + " bytes", false);
            }

            byte[] bytes = Files.readAllBytes(filePath);
            String base64 = Base64.getEncoder().encodeToString(bytes);
            return new AudioDataPayload(base64, bytes.length);
        } catch (IOException e) {
            throw new AsrProviderException("腾讯云 ASR 读取本地音频失败: " + filePath, true, e);
        }
    }

    private void validateConfig(MeetingTask task) {
        if (isBlank(properties.getTencentSecretId()) || isBlank(properties.getTencentSecretKey())) {
            throw new AsrProviderException("腾讯云 ASR 配置缺失：tencentSecretId/tencentSecretKey", false);
        }
        if (isBlank(properties.getTencentRegion())) {
            throw new AsrProviderException("腾讯云 ASR 配置缺失：tencentRegion", false);
        }
        if (isBlank(properties.getTencentEngineModelType())) {
            throw new AsrProviderException("腾讯云 ASR 配置缺失：tencentEngineModelType", false);
        }
        if (properties.getTencentSourceType() != 0 && properties.getTencentSourceType() != 1) {
            throw new AsrProviderException("腾讯云 ASR 配置错误：tencentSourceType 仅支持 0 或 1", false);
        }
        if (properties.getTencentChannelNum() <= 0) {
            throw new AsrProviderException("腾讯云 ASR 配置错误：tencentChannelNum 必须大于 0", false);
        }

        if (properties.getTencentSourceType() == 0 && isBlank(properties.getTencentAudioBaseUrl())) {
            throw new AsrProviderException("腾讯云 ASR 配置缺失：sourceType=0 时需设置 tencentAudioBaseUrl", false);
        }
        if (task == null || isBlank(task.getAudioFilePath())) {
            throw new AsrProviderException("腾讯云 ASR 参数错误：audioFilePath 不能为空", false);
        }
    }

    private String buildAudioUrl(String relativePath) {
        String base = properties.getTencentAudioBaseUrl().trim();
        String rel = relativePath == null ? "" : relativePath.trim();
        if (base.endsWith("/") && rel.startsWith("/")) {
            return base + rel.substring(1);
        }
        if (!base.endsWith("/") && !rel.startsWith("/")) {
            return base + "/" + rel;
        }
        return base + rel;
    }

    private boolean isRetryable(TencentCloudSDKException e) {
        if (e == null || e.getErrorCode() == null) {
            return true;
        }
        String code = e.getErrorCode();
        return code.contains("LimitExceeded")
                || code.contains("InternalError")
                || code.contains("RequestTimeout")
                || code.contains("ResourceUnavailable");
    }

    private String buildSdkErrorMessage(String prefix, TencentCloudSDKException e) {
        String code = e == null ? null : e.getErrorCode();
        String message = e == null ? null : e.getMessage();
        if (code == null || code.isBlank()) {
            return prefix + ": " + (message == null ? "未知错误" : message);
        }
        return prefix + "(" + code + "): " + (message == null ? "未知错误" : message);
    }

    private String safeLower(String value) {
        return value == null ? "" : value.toLowerCase();
    }

    private void sleepPoll(String taskId, long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AsrProviderException("腾讯云 ASR 轮询被中断, taskId=" + taskId, true, e);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record AudioDataPayload(String base64Data, long dataLen) {
    }
}
