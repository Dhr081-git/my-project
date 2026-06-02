package com.kama.jchatmind.mapper;

import com.kama.jchatmind.model.entity.MeetingSegment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MeetingSegmentMapper {
    int insert(MeetingSegment meetingSegment);

    int batchInsert(@Param("segments") List<MeetingSegment> segments);

    int deleteByMeetingTaskId(@Param("meetingTaskId") String meetingTaskId);

    List<MeetingSegment> selectByMeetingTaskId(@Param("meetingTaskId") String meetingTaskId);

    List<MeetingSegment> similaritySearchByTask(
            @Param("meetingTaskId") String meetingTaskId,
            @Param("vectorLiteral") String vectorLiteral,
            @Param("limit") int limit
    );
}
