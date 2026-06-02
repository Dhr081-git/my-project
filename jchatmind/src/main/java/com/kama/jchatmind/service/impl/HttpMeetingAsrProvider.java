package com.kama.jchatmind.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kama.jchatmind.config.MeetingAsrProperties;
import com.kama.jchatmind.exception.AsrProviderException;
import com.kama.jchatmind.model.entity.MeetingTask;
import com.kama.jchatmind.service.MeetingAsrProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "meeting.asr", name = "enabled", havingValue = "true")
@ConditionalOnProperty(prefix = "meeting.asr", name = "provider", havingValue = "http", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class HttpMeetingAsrProvider implements MeetingAsrProvider {

    private final MeetingAsrProperties properties;
    private final RestTemplateBuilder restTemplateBuilder;
    private final ObjectMapper objectMapper;

    @Override
    public String transcribe(MeetingTask task) {
        if (properties.getEndpoint() == null || properties.getEndpoint().isBlank()) {
            throw new AsrProviderException("ASR endpoint 未配置", false);
        }

        RestTemplate restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(properties.getTimeoutMillis()))
                .setReadTimeout(Duration.ofMillis(properties.getTimeoutMillis()))
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        properties.getHeaders().forEach(headers::set);

        Map<String, Object> payload = new HashMap<>();
        payload.put("taskId", task.getId());
        payload.put("title", task.getTitle());
        payload.put("audioFilePath", task.getAudioFilePath());
        payload.put("audioFormat", task.getAudioFormat());

        try {
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(properties.getEndpoint(), request, String.class);
            String body = response.getBody();
            if (body == null || body.isBlank()) {
                throw new AsrProviderException("ASR 服务返回为空", false);
            }

            String transcript = extractTranscript(body, properties.getTranscriptJsonPath());
            if (transcript == null || transcript.isBlank()) {
                throw new AsrProviderException("ASR 转写结果为空", false);
            }
            return transcript;
        } catch (HttpStatusCodeException e) {
            boolean retryable = e.getStatusCode().is5xxServerError();
            String message = "ASR 服务返回错误状态: " + e.getRawStatusCode();
            if (retryable) {
                log.warn("调用 ASR 服务 5xx 失败, taskId={}, status={}", task.getId(), e.getRawStatusCode());
            }
            throw new AsrProviderException(message, retryable, e);
        } catch (ResourceAccessException e) {
            log.warn("调用 ASR 服务超时或网络异常, taskId={}", task.getId(), e);
            throw new AsrProviderException("调用 ASR 服务超时或网络异常", true, e);
        } catch (AsrProviderException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用 ASR 服务失败, taskId={}", task.getId(), e);
            throw new AsrProviderException("调用 ASR 服务失败: " + e.getMessage(), true, e);
        }
    }

    private String extractTranscript(String responseBody, String path) throws Exception {
        JsonNode current = objectMapper.readTree(responseBody);
        if (path == null || path.isBlank()) {
            return current.isTextual() ? current.asText() : null;
        }

        String[] segments = path.split("\\.");
        for (String segment : segments) {
            if (current == null) {
                return null;
            }
            current = current.get(segment);
        }

        if (current == null || current.isNull()) {
            return null;
        }

        if (current.isTextual()) {
            return current.asText();
        }

        return current.toString();
    }
}
