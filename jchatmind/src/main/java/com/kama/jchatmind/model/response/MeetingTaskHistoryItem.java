package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MeetingTaskHistoryItem {
    private String taskId;
    private String title;
    private String status;
    private String createdAt;
    private String updatedAt;
    private Boolean hasGeneratedSummary;
}
