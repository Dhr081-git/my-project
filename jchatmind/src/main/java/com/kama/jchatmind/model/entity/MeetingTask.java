package com.kama.jchatmind.model.entity;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class MeetingTask {
    private String id;
    private String title;
    private String audioFilePath;
    private String audioFormat;
    private Long audioSize;
    private String status;
    private String transcriptText;
    private String generatedSummary;
    private String editedSummary;
    private String failReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
