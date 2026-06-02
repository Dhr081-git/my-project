package com.kama.jchatmind.controller;

import com.kama.jchatmind.model.common.ApiResponse;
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
import com.kama.jchatmind.service.MeetingTaskFacadeService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@AllArgsConstructor
@Validated
public class MeetingTaskController {

    private final MeetingTaskFacadeService meetingTaskFacadeService;

    @PostMapping("/meeting-tasks")
    public ApiResponse<UploadMeetingAudioResponse> uploadAudio(
            @RequestParam(value = "title", required = false) String title,
            @RequestParam("audioFile") MultipartFile audioFile) {
        return ApiResponse.success(meetingTaskFacadeService.uploadAudio(title, audioFile));
    }

    @PostMapping("/meeting-tasks/{taskId}/generate-summary")
    public ApiResponse<TriggerMeetingSummaryResponse> triggerGenerateSummary(
            @PathVariable String taskId,
            @Valid @RequestBody(required = false) GenerateMeetingSummaryRequest request) {
        return ApiResponse.success(meetingTaskFacadeService.triggerGenerateSummary(taskId, request));
    }

    @GetMapping("/meeting-tasks/{taskId}")
    public ApiResponse<MeetingTaskDetailResponse> getTaskDetail(@PathVariable String taskId) {
        return ApiResponse.success(meetingTaskFacadeService.getTaskDetail(taskId));
    }

    @PutMapping("/meeting-tasks/{taskId}/summary")
    public ApiResponse<UpdateMeetingSummaryResponse> updateSummary(
            @PathVariable String taskId,
            @Valid @RequestBody UpdateMeetingSummaryRequest request) {
        return ApiResponse.success(meetingTaskFacadeService.updateSummary(taskId, request));
    }

    @GetMapping("/meeting-tasks/{taskId}/segments/search")
    public ApiResponse<SearchMeetingSegmentsResponse> searchMeetingSegments(
            @PathVariable String taskId,
            @RequestParam String query,
            @RequestParam(defaultValue = "5") Integer topK) {
        return ApiResponse.success(meetingTaskFacadeService.searchMeetingSegments(taskId, query, topK));
    }

    @GetMapping("/meeting-tasks")
    public ApiResponse<GetMeetingTaskHistoryResponse> queryHistory(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.success(meetingTaskFacadeService.queryHistory(page, size, status, keyword));
    }

    @PostMapping("/meeting-tasks/{taskId}/emails")
    public ApiResponse<SendMeetingEmailResponse> sendEmail(
            @PathVariable String taskId,
            @Valid @RequestBody SendMeetingEmailRequest request) {
        return ApiResponse.success(meetingTaskFacadeService.sendMeetingEmail(taskId, request));
    }

    @DeleteMapping("/meeting-tasks/{taskId}")
    public ApiResponse<Void> deleteTask(@PathVariable String taskId) {
        meetingTaskFacadeService.deleteTask(taskId);
        return ApiResponse.success();
    }
}
