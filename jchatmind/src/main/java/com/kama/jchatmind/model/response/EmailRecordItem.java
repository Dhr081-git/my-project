package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EmailRecordItem {
    private String id;
    private String recipients;
    private String cc;
    private String subject;
    private String sendStatus;
    private String errorMessage;
    private String sentAt;
    private String createdAt;
}
