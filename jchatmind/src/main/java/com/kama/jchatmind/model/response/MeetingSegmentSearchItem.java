package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MeetingSegmentSearchItem {
    private String segmentId;
    private Integer segmentIndex;
    private String content;
    private String metadata;
}
