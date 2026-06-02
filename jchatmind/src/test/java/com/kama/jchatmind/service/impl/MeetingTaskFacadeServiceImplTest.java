package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.config.MeetingAsrProperties;
import com.kama.jchatmind.exception.AsrProviderException;
import com.kama.jchatmind.exception.BizException;
import com.kama.jchatmind.exception.ErrorCode;
import com.kama.jchatmind.mapper.EmailRecordMapper;
import com.kama.jchatmind.mapper.MeetingSegmentMapper;
import com.kama.jchatmind.mapper.MeetingTaskMapper;
import com.kama.jchatmind.model.entity.MeetingTask;
import com.kama.jchatmind.model.response.TriggerMeetingSummaryResponse;
import com.kama.jchatmind.service.MeetingAsrProvider;
import com.kama.jchatmind.service.MeetingSummaryProvider;
import com.kama.jchatmind.service.MeetingTaskStatusFlowValidator;
import com.kama.jchatmind.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeetingTaskFacadeServiceImplTest {

    @Mock
    private MeetingTaskMapper meetingTaskMapper;

    @Mock
    private EmailRecordMapper emailRecordMapper;

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private MeetingTaskStatusFlowValidator statusFlowValidator;

    @Mock
    private MeetingAsrProvider meetingAsrProvider;

    @Mock
    private MeetingSummaryProvider meetingSummaryProvider;

    @Mock
    private RagService ragService;

    @Mock
    private MeetingSegmentMapper meetingSegmentMapper;

    private MeetingAsrProperties meetingAsrProperties;

    private MeetingTaskFacadeServiceImpl service;

    @BeforeEach
    void setUp() {
        meetingAsrProperties = new MeetingAsrProperties();
        meetingAsrProperties.setMaxRetries(2);
        meetingAsrProperties.setInitialBackoffMillis(0L);
        meetingAsrProperties.setMaxBackoffMillis(0L);
        meetingAsrProperties.setBackoffMultiplier(2.0);

        Executor directExecutor = Runnable::run;
        service = new MeetingTaskFacadeServiceImpl(
                meetingTaskMapper,
                emailRecordMapper,
                mailSender,
                statusFlowValidator,
                meetingAsrProvider,
                meetingSummaryProvider,
                ragService,
                meetingSegmentMapper,
                meetingAsrProperties,
                directExecutor
        );
    }

    @Test
    void shouldRetryAndSucceedWhenAsrTransientFailure() {
        MeetingTask task = buildTask("UPLOADED");
        when(meetingTaskMapper.selectById("task-1")).thenReturn(task);
        when(meetingTaskMapper.compareAndSetStatus("task-1", "UPLOADED", "TRANSCRIBING", null)).thenReturn(1);
        when(meetingTaskMapper.updateById(any(MeetingTask.class))).thenReturn(1);
        when(meetingAsrProvider.transcribe(task))
                .thenThrow(new AsrProviderException("timeout", true))
                .thenReturn("hello transcript");
        when(meetingSummaryProvider.generateSummary("demo", "hello transcript", "zh-CN"))
                .thenReturn("summary");
        when(ragService.embed(any())).thenReturn(new float[]{0.1f, 0.2f});
        when(meetingSegmentMapper.deleteByMeetingTaskId("task-id")).thenReturn(0);
        when(meetingSegmentMapper.batchInsert(any())).thenReturn(1);

        TriggerMeetingSummaryResponse response = service.triggerGenerateSummary("task-1", null);

        assertEquals("task-1", response.getTaskId());
        assertEquals("TRANSCRIBING", response.getStatus());
        assertEquals("PENDING_EDIT", task.getStatus());
        assertEquals("hello transcript", task.getTranscriptText());
        assertEquals("summary", task.getGeneratedSummary());
        verify(meetingAsrProvider, times(2)).transcribe(task);
    }

    @Test
    void shouldFailAfterMaxRetriesExhausted() {
        MeetingTask task = buildTask("UPLOADED");
        when(meetingTaskMapper.selectById("task-2")).thenReturn(task);
        when(meetingTaskMapper.compareAndSetStatus("task-2", "UPLOADED", "TRANSCRIBING", null)).thenReturn(1);
        when(meetingTaskMapper.updateById(any(MeetingTask.class))).thenReturn(1);
        when(meetingAsrProvider.transcribe(task))
                .thenThrow(new AsrProviderException("network down", true));

        TriggerMeetingSummaryResponse response = service.triggerGenerateSummary("task-2", null);

        assertEquals("task-2", response.getTaskId());
        assertEquals("TRANSCRIBING", response.getStatus());
        assertEquals("FAILED", task.getStatus());
        assertTrue(task.getFailReason().contains("ASR 转写失败"));
        assertTrue(task.getFailReason().contains("重试"));
        verify(meetingAsrProvider, times(3)).transcribe(task);
        verify(meetingSummaryProvider, never()).generateSummary(any(), any(), any());
    }

    @Test
    void shouldFailImmediatelyWhenAsrNonRetryable() {
        MeetingTask task = buildTask("UPLOADED");
        when(meetingTaskMapper.selectById("task-3")).thenReturn(task);
        when(meetingTaskMapper.compareAndSetStatus("task-3", "UPLOADED", "TRANSCRIBING", null)).thenReturn(1);
        when(meetingTaskMapper.updateById(any(MeetingTask.class))).thenReturn(1);
        when(meetingAsrProvider.transcribe(task))
                .thenThrow(new AsrProviderException("bad request", false));

        TriggerMeetingSummaryResponse response = service.triggerGenerateSummary("task-3", null);

        assertEquals("task-3", response.getTaskId());
        assertEquals("TRANSCRIBING", response.getStatus());
        assertEquals("FAILED", task.getStatus());
        assertTrue(task.getFailReason().contains("bad request"));
        verify(meetingAsrProvider, times(1)).transcribe(task);
        verify(meetingSummaryProvider, never()).generateSummary(any(), any(), any());
    }

    @Test
    void shouldRejectWhenTaskAlreadyProcessingForIdempotency() {
        MeetingTask task = buildTask("TRANSCRIBING");
        when(meetingTaskMapper.selectById("task-4")).thenReturn(task);

        BizException ex = assertThrows(BizException.class,
                () -> service.triggerGenerateSummary("task-4", null));

        assertEquals(ErrorCode.INVALID_STATUS_TRANSITION.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains("当前状态不允许触发生成"));
        verify(meetingTaskMapper, never()).compareAndSetStatus(eq("task-4"), any(), any(), any());
        verify(meetingTaskMapper, never()).updateById(any(MeetingTask.class));
        verify(meetingAsrProvider, never()).transcribe(any(MeetingTask.class));
    }

    private MeetingTask buildTask(String status) {
        LocalDateTime now = LocalDateTime.now();
        return MeetingTask.builder()
                .id("task-id")
                .title("demo")
                .audioFilePath("task-id/audio.mp3")
                .audioFormat("mp3")
                .audioSize(1024L)
                .status(status)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
