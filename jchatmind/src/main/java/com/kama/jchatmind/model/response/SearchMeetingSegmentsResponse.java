package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SearchMeetingSegmentsResponse {
    private String taskId;
    private String query;
    private Integer topK;
    private MeetingSegmentSearchItem[] segments;
}
