package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TriggerMeetingSummaryResponse {
    private String taskId;
    private String status;
    private String jobId;
    private String triggeredAt;
}
