package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MeetingTaskDetailResponse {
    private String taskId;
    private String title;
    private String status;
    private String audioFilePath;
    private String audioFormat;
    private Long audioSize;
    private String transcriptText;
    private String generatedSummary;
    private String editedSummary;
    private String failReason;
    private String createdAt;
    private String updatedAt;
    private EmailRecordItem[] emailRecords;
}
