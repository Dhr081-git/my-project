package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UpdateMeetingSummaryResponse {
    private String taskId;
    private String status;
    private String updatedAt;
}
