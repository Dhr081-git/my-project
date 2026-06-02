package com.kama.jchatmind.mapper;

import com.kama.jchatmind.model.entity.EmailRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EmailRecordMapper {
    int insert(EmailRecord emailRecord);

    int updateById(EmailRecord emailRecord);

    List<EmailRecord> selectRecentByMeetingTaskId(@Param("meetingTaskId") String meetingTaskId,
                                                  @Param("limit") Integer limit);
}
