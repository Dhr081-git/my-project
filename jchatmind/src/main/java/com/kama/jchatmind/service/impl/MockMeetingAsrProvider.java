package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.model.entity.MeetingTask;
import com.kama.jchatmind.service.MeetingAsrProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "meeting.asr", name = "enabled", havingValue = "false", matchIfMissing = true)
public class MockMeetingAsrProvider implements MeetingAsrProvider {

    @Override
    public String transcribe(MeetingTask task) {
        return "[MVP模拟转写] 这是转写文本占位。后续将接入 ASR Provider。";
    }
}
