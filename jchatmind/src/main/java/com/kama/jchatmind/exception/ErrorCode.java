package com.kama.jchatmind.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorCode {
    BAD_REQUEST(400, "请求参数错误"),
    VALIDATION_ERROR(4001, "参数校验失败"),
    TASK_NOT_FOUND(4041, "会议任务不存在"),
    INVALID_STATUS_TRANSITION(4091, "任务状态流转非法"),
    AUDIO_FILE_INVALID(4002, "音频文件不合法"),
    AUDIO_FILE_SAVE_FAILED(5001, "音频文件保存失败"),
    TASK_CREATE_FAILED(5002, "创建会议任务失败"),
    TASK_UPDATE_FAILED(5003, "更新会议任务失败"),
    EMAIL_SEND_FAILED(5004, "邮件发送失败"),
    EMAIL_RECORD_SAVE_FAILED(5005, "邮件记录保存失败"),
    INTERNAL_ERROR(5000, "服务器内部错误");

    private final int code;
    private final String defaultMessage;
}
