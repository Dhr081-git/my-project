package com.kama.jchatmind.model.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GetMeetingTaskHistoryResponse {
    private Integer page;
    private Integer size;
    private Long total;
    private MeetingTaskHistoryItem[] records;
}
