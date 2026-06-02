package com.kama.jchatmind.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/dev/mock-asr")
public class MockAsrProviderController {

    @PostMapping("/transcribe")
    public ResponseEntity<Map<String, Object>> transcribe(@RequestBody Map<String, Object> request) {
        String taskId = String.valueOf(request.getOrDefault("taskId", "unknown-task"));
        String title = String.valueOf(request.getOrDefault("title", "未命名会议"));
        String audioFilePath = String.valueOf(request.getOrDefault("audioFilePath", ""));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("transcript", "[MockASR] taskId=" + taskId
                + "，标题=" + title
                + "，音频路径=" + audioFilePath
                + "。这是本地联调生成的转写文本。");
        data.put("language", "zh-CN");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("code", 0);
        response.put("message", "ok");
        response.put("requestId", "mock-" + taskId);
        response.put("timestamp", OffsetDateTime.now().toString());
        response.put("data", data);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/transcribe/timeout")
    public ResponseEntity<Map<String, Object>> timeout(@RequestParam(defaultValue = "20000") long sleepMillis)
            throws InterruptedException {
        Thread.sleep(sleepMillis);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("code", 0);
        response.put("message", "ok-after-timeout");
        response.put("data", Map.of("transcript", "timeout-test transcript"));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/transcribe/fail")
    public ResponseEntity<Map<String, Object>> fail(@RequestParam(defaultValue = "500") int status) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("code", 1001);
        response.put("message", "mock-fail");
        response.put("data", Map.of());
        return ResponseEntity.status(status).body(response);
    }
}
