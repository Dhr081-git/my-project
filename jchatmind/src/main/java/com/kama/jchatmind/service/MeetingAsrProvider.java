package com.kama.jchatmind.service;

import com.kama.jchatmind.model.entity.MeetingTask;

public interface MeetingAsrProvider {

    String transcribe(MeetingTask task);
}
