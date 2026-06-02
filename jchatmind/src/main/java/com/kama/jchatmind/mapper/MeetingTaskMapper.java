package com.kama.jchatmind.mapper;

import com.kama.jchatmind.model.entity.MeetingTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MeetingTaskMapper {
    int insert(MeetingTask meetingTask);

    MeetingTask selectById(String id);

    List<MeetingTask> selectPage(@Param("status") String status,
                                 @Param("keyword") String keyword,
                                 @Param("offset") int offset,
                                 @Param("size") int size);

    long count(@Param("status") String status,
               @Param("keyword") String keyword);

    int updateById(MeetingTask meetingTask);

    int compareAndSetStatus(@Param("id") String id,
                            @Param("expectedStatus") String expectedStatus,
                            @Param("targetStatus") String targetStatus,
                            @Param("failReason") String failReason);

    int updateSummaryById(MeetingTask meetingTask);

    int deleteById(@Param("id") String id);
}
