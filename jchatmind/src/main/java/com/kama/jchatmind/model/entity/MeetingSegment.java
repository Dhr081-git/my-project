package com.kama.jchatmind.model.entity;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class MeetingSegment {
    private String id;
    private String meetingTaskId;
    private Integer segmentIndex;
    private String content;
    private String metadata;
    private float[] embedding;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
