package com.kama.jchatmind.model.entity;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class EmailRecord {
    private String id;
    private String meetingTaskId;
    private String recipients;
    private String cc;
    private String subject;
    private String contentSnapshot;
    private String sendStatus;
    private String errorMessage;
    private LocalDateTime sentAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
