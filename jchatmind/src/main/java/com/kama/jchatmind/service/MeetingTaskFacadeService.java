package com.kama.jchatmind.service;

import com.kama.jchatmind.model.request.GenerateMeetingSummaryRequest;
import com.kama.jchatmind.model.request.SendMeetingEmailRequest;
import com.kama.jchatmind.model.request.UpdateMeetingSummaryRequest;
import com.kama.jchatmind.model.response.GetMeetingTaskHistoryResponse;
import com.kama.jchatmind.model.response.MeetingTaskDetailResponse;
import com.kama.jchatmind.model.response.SearchMeetingSegmentsResponse;
import com.kama.jchatmind.model.response.SendMeetingEmailResponse;
import com.kama.jchatmind.model.response.TriggerMeetingSummaryResponse;
import com.kama.jchatmind.model.response.UpdateMeetingSummaryResponse;
import com.kama.jchatmind.model.response.UploadMeetingAudioResponse;
import org.springframework.web.multipart.MultipartFile;

public interface MeetingTaskFacadeService {
    UploadMeetingAudioResponse uploadAudio(String title, MultipartFile audioFile);

    TriggerMeetingSummaryResponse triggerGenerateSummary(String taskId, GenerateMeetingSummaryRequest request);

    GetMeetingTaskHistoryResponse queryHistory(Integer page, Integer size, String status, String keyword);

    MeetingTaskDetailResponse getTaskDetail(String taskId);

    UpdateMeetingSummaryResponse updateSummary(String taskId, UpdateMeetingSummaryRequest request);

    SendMeetingEmailResponse sendMeetingEmail(String taskId, SendMeetingEmailRequest request);

    SearchMeetingSegmentsResponse searchMeetingSegments(String taskId, String query, Integer topK);

    void deleteTask(String taskId);
}
