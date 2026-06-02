package com.kama.jchatmind.service;

import com.kama.jchatmind.exception.BizException;
import com.kama.jchatmind.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Map;

@Component
public class MeetingTaskStatusFlowValidator {

    private static final Map<MeetingTaskStatus, EnumSet<MeetingTaskStatus>> TRANSITIONS = Map.of(
            MeetingTaskStatus.UPLOADED, EnumSet.of(MeetingTaskStatus.TRANSCRIBING, MeetingTaskStatus.PENDING_SEND, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.TRANSCRIBING, EnumSet.of(MeetingTaskStatus.TRANSCRIBED, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.TRANSCRIBED, EnumSet.of(MeetingTaskStatus.GENERATING_SUMMARY, MeetingTaskStatus.PENDING_SEND, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.GENERATING_SUMMARY, EnumSet.of(MeetingTaskStatus.PENDING_EDIT, MeetingTaskStatus.PENDING_SEND, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.PENDING_EDIT, EnumSet.of(MeetingTaskStatus.PENDING_SEND, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.PENDING_SEND, EnumSet.of(MeetingTaskStatus.SENT, MeetingTaskStatus.FAILED),
            MeetingTaskStatus.FAILED, EnumSet.of(MeetingTaskStatus.TRANSCRIBING, MeetingTaskStatus.GENERATING_SUMMARY, MeetingTaskStatus.PENDING_SEND),
            MeetingTaskStatus.SENT, EnumSet.of(MeetingTaskStatus.PENDING_SEND, MeetingTaskStatus.FAILED)
    );

    public void validateTransition(String currentStatus, String targetStatus) {
        MeetingTaskStatus current = MeetingTaskStatus.from(currentStatus);
        MeetingTaskStatus target = MeetingTaskStatus.from(targetStatus);

        EnumSet<MeetingTaskStatus> allowed = TRANSITIONS.get(current);
        if (allowed == null || !allowed.contains(target)) {
            throw new BizException(
                    ErrorCode.INVALID_STATUS_TRANSITION,
                    String.format("不允许状态流转: %s -> %s", current.name(), target.name())
            );
        }
    }

    public enum MeetingTaskStatus {
        UPLOADED,
        TRANSCRIBING,
        TRANSCRIBED,
        GENERATING_SUMMARY,
        PENDING_EDIT,
        PENDING_SEND,
        SENT,
        FAILED;

        public static MeetingTaskStatus from(String raw) {
            if (raw == null || raw.isBlank()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "任务状态不能为空");
            }
            try {
                return MeetingTaskStatus.valueOf(raw.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new BizException(ErrorCode.BAD_REQUEST, "未知任务状态: " + raw);
            }
        }
    }
}
