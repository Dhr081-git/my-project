package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SendMeetingEmailResponse {
    private String emailRecordId;
    private String taskId;
    private String sendStatus;
    private String sentAt;
}
