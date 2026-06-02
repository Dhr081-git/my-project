package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UploadMeetingAudioResponse {
    private String taskId;
    private String title;
    private String audioFileName;
    private String audioFormat;
    private Long audioSize;
    private String status;
    private String createdAt;
}
