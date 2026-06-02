package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.config.MeetingAsrProperties;
import com.kama.jchatmind.exception.AsrProviderException;
import com.kama.jchatmind.exception.BizException;
import com.kama.jchatmind.exception.ErrorCode;
import com.kama.jchatmind.mapper.EmailRecordMapper;
import com.kama.jchatmind.mapper.MeetingSegmentMapper;
import com.kama.jchatmind.mapper.MeetingTaskMapper;
import com.kama.jchatmind.model.entity.EmailRecord;
import com.kama.jchatmind.model.entity.MeetingSegment;
import com.kama.jchatmind.model.entity.MeetingTask;
import com.kama.jchatmind.model.request.GenerateMeetingSummaryRequest;
import com.kama.jchatmind.model.request.SendMeetingEmailRequest;
import com.kama.jchatmind.model.request.UpdateMeetingSummaryRequest;
import com.kama.jchatmind.model.response.EmailRecordItem;
import com.kama.jchatmind.model.response.GetMeetingTaskHistoryResponse;
import com.kama.jchatmind.model.response.MeetingSegmentSearchItem;
import com.kama.jchatmind.model.response.MeetingTaskDetailResponse;
import com.kama.jchatmind.model.response.MeetingTaskHistoryItem;
import com.kama.jchatmind.model.response.SearchMeetingSegmentsResponse;
import com.kama.jchatmind.model.response.SendMeetingEmailResponse;
import com.kama.jchatmind.model.response.TriggerMeetingSummaryResponse;
import com.kama.jchatmind.model.response.UpdateMeetingSummaryResponse;
import com.kama.jchatmind.model.response.UploadMeetingAudioResponse;
import com.kama.jchatmind.service.MeetingAsrProvider;
import com.kama.jchatmind.service.MeetingSummaryProvider;
import com.kama.jchatmind.service.MeetingTaskFacadeService;
import com.kama.jchatmind.service.MeetingTaskStatusFlowValidator;
import com.kama.jchatmind.service.RagService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class MeetingTaskFacadeServiceImpl implements MeetingTaskFacadeService {

    private static final long MAX_AUDIO_SIZE = 200L * 1024 * 1024;
    private static final int SEGMENT_MAX_LENGTH = 500;
    private static final long GENERATE_TIMEOUT_SECONDS = 300L;

    private final MeetingTaskMapper meetingTaskMapper;
    private final EmailRecordMapper emailRecordMapper;
    private final JavaMailSender mailSender;
    private final MeetingTaskStatusFlowValidator statusFlowValidator;
    private final MeetingAsrProvider meetingAsrProvider;
    private final MeetingSummaryProvider meetingSummaryProvider;
    private final RagService ragService;
    private final MeetingSegmentMapper meetingSegmentMapper;
    private final MeetingAsrProperties meetingAsrProperties;
    @Qualifier("taskExecutor")
    private final Executor taskExecutor;

    @Value("${spring.mail.username}")
    private String mailFrom;

    @Value("${meeting.storage.base-path:./data/meetings}")
    private String meetingStoragePath;

    @Override
    public UploadMeetingAudioResponse uploadAudio(String title, MultipartFile audioFile) {
        validateAudioFile(audioFile);

        String ext = getFileType(audioFile.getOriginalFilename());
        String normalizedTitle = (title == null || title.isBlank())
                ? "会议纪要-" + LocalDateTime.now()
                : title.trim();

        String taskId = createTaskId();
        String relativeFilePath = saveAudioFile(taskId, ext, audioFile);
        LocalDateTime now = LocalDateTime.now();

        MeetingTask task = MeetingTask.builder()
                .id(taskId)
                .title(normalizedTitle)
                .audioFilePath(relativeFilePath)
                .audioFormat(ext)
                .audioSize(audioFile.getSize())
                .status("UPLOADED")
                .createdAt(now)
                .updatedAt(now)
                .build();

        int inserted = meetingTaskMapper.insert(task);
        if (inserted <= 0) {
            throw new BizException(ErrorCode.TASK_CREATE_FAILED);
        }

        return UploadMeetingAudioResponse.builder()
                .taskId(taskId)
                .title(task.getTitle())
                .audioFileName(audioFile.getOriginalFilename())
                .audioFormat(ext)
                .audioSize(audioFile.getSize())
                .status(task.getStatus())
                .createdAt(now.toString())
                .build();
    }

    @Override
    public TriggerMeetingSummaryResponse triggerGenerateSummary(String taskId, GenerateMeetingSummaryRequest request) {
        MeetingTask task = getTaskOrThrow(taskId);
        String currentStatus = task.getStatus();
        if (!"UPLOADED".equals(currentStatus) && !"FAILED".equals(currentStatus)) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "当前状态不允许触发生成: " + currentStatus);
        }

        int locked = meetingTaskMapper.compareAndSetStatus(taskId, currentStatus, "TRANSCRIBING", null);
        if (locked <= 0) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "任务正在处理中或状态已变更，请刷新后重试");
        }

        String language = request == null || request.getLanguage() == null || request.getLanguage().isBlank()
                ? "zh-CN"
                : request.getLanguage();
        String jobId = "job_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        CompletableFuture.runAsync(() -> runGenerateSummaryPipeline(taskId, language), taskExecutor)
                .orTimeout(GENERATE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .exceptionally(ex -> {
                    Throwable cause = unwrapAsyncException(ex);
                    if (cause instanceof TimeoutException) {
                        handleGenerateFailure(taskId, cause);
                    }
                    return null;
                });

        return TriggerMeetingSummaryResponse.builder()
                .taskId(taskId)
                .status("TRANSCRIBING")
                .jobId(jobId)
                .triggeredAt(LocalDateTime.now().toString())
                .build();
    }

    @Override
    public GetMeetingTaskHistoryResponse queryHistory(Integer page, Integer size, String status, String keyword) {
        int validPage = page == null || page < 1 ? 1 : page;
        int validSize = size == null || size < 1 ? 10 : Math.min(size, 100);
        int offset = (validPage - 1) * validSize;

        List<MeetingTask> tasks = meetingTaskMapper.selectPage(status, keyword, offset, validSize);
        long total = meetingTaskMapper.count(status, keyword);

        List<MeetingTaskHistoryItem> records = new ArrayList<>();
        for (MeetingTask task : tasks) {
            records.add(MeetingTaskHistoryItem.builder()
                    .taskId(task.getId())
                    .title(task.getTitle())
                    .status(task.getStatus())
                    .createdAt(task.getCreatedAt() == null ? null : task.getCreatedAt().toString())
                    .updatedAt(task.getUpdatedAt() == null ? null : task.getUpdatedAt().toString())
                    .hasGeneratedSummary(task.getGeneratedSummary() != null && !task.getGeneratedSummary().isBlank())
                    .build());
        }

        return GetMeetingTaskHistoryResponse.builder()
                .page(validPage)
                .size(validSize)
                .total(total)
                .records(records.toArray(new MeetingTaskHistoryItem[0]))
                .build();
    }

    @Override
    public MeetingTaskDetailResponse getTaskDetail(String taskId) {
        MeetingTask task = getTaskOrThrow(taskId);
        List<EmailRecord> emailRecords = emailRecordMapper.selectRecentByMeetingTaskId(taskId, 20);
        List<EmailRecordItem> emailItems = new ArrayList<>();
        for (EmailRecord emailRecord : emailRecords) {
            emailItems.add(EmailRecordItem.builder()
                    .id(emailRecord.getId())
                    .recipients(emailRecord.getRecipients())
                    .cc(emailRecord.getCc())
                    .subject(emailRecord.getSubject())
                    .sendStatus(emailRecord.getSendStatus())
                    .errorMessage(emailRecord.getErrorMessage())
                    .sentAt(emailRecord.getSentAt() == null ? null : emailRecord.getSentAt().toString())
                    .createdAt(emailRecord.getCreatedAt() == null ? null : emailRecord.getCreatedAt().toString())
                    .build());
        }

        return MeetingTaskDetailResponse.builder()
                .taskId(task.getId())
                .title(task.getTitle())
                .status(task.getStatus())
                .audioFilePath(task.getAudioFilePath())
                .audioFormat(task.getAudioFormat())
                .audioSize(task.getAudioSize())
                .transcriptText(task.getTranscriptText())
                .generatedSummary(task.getGeneratedSummary())
                .editedSummary(task.getEditedSummary())
                .failReason(task.getFailReason())
                .createdAt(task.getCreatedAt() == null ? null : task.getCreatedAt().toString())
                .updatedAt(task.getUpdatedAt() == null ? null : task.getUpdatedAt().toString())
                .emailRecords(emailItems.toArray(new EmailRecordItem[0]))
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UpdateMeetingSummaryResponse updateSummary(String taskId, UpdateMeetingSummaryRequest request) {
        MeetingTask task = getTaskOrThrow(taskId);
        String targetStatus = "PENDING_SEND";
        statusFlowValidator.validateTransition(task.getStatus(), targetStatus);

        task.setTitle(request.getTitle().trim());
        task.setEditedSummary(request.getContent().trim());
        task.setStatus(targetStatus);
        task.setFailReason(null);

        int updated = meetingTaskMapper.updateSummaryById(task);
        if (updated <= 0) {
            throw new BizException(ErrorCode.TASK_UPDATE_FAILED, "保存会议纪要失败");
        }

        return UpdateMeetingSummaryResponse.builder()
                .taskId(taskId)
                .status(targetStatus)
                .updatedAt(LocalDateTime.now().toString())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SendMeetingEmailResponse sendMeetingEmail(String taskId, SendMeetingEmailRequest request) {
        MeetingTask task = getTaskOrThrow(taskId);
        if (!"PENDING_SEND".equals(task.getStatus())) {
            statusFlowValidator.validateTransition(task.getStatus(), "PENDING_SEND");
            task.setStatus("PENDING_SEND");
        }

        String content = (request.getContent() == null || request.getContent().isBlank())
                ? (task.getEditedSummary() == null ? task.getGeneratedSummary() : task.getEditedSummary())
                : request.getContent();

        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "纪要内容为空，请先生成或编辑纪要");
        }

        LocalDateTime now = LocalDateTime.now();
        EmailRecord emailRecord = EmailRecord.builder()
                .id(createTaskId())
                .meetingTaskId(taskId)
                .recipients(String.join(",", request.getRecipients()))
                .cc(request.getCc() == null ? null : String.join(",", request.getCc()))
                .subject(request.getSubject())
                .contentSnapshot(content)
                .sendStatus("PENDING")
                .createdAt(now)
                .updatedAt(now)
                .build();

        int inserted = emailRecordMapper.insert(emailRecord);
        if (inserted <= 0) {
            throw new BizException(ErrorCode.EMAIL_RECORD_SAVE_FAILED);
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(request.getRecipients().toArray(new String[0]));
            if (request.getCc() != null && !request.getCc().isEmpty()) {
                message.setCc(request.getCc().toArray(new String[0]));
            }
            message.setSubject(request.getSubject());
            message.setText(content);
            mailSender.send(message);

            statusFlowValidator.validateTransition(task.getStatus(), "SENT");
            task.setStatus("SENT");
            task.setFailReason(null);

            emailRecord.setSendStatus("SUCCESS");
            emailRecord.setErrorMessage(null);
            emailRecord.setSentAt(LocalDateTime.now());
        } catch (Exception e) {
            log.error("邮件发送失败, taskId={}", taskId, e);
            emailRecord.setSendStatus("FAILED");
            emailRecord.setErrorMessage(e.getMessage());
            emailRecord.setSentAt(null);
            try {
                statusFlowValidator.validateTransition(task.getStatus(), "FAILED");
                task.setStatus("FAILED");
            } catch (BizException transitionException) {
                task.setStatus("FAILED");
            }
            task.setFailReason("邮件发送失败: " + e.getMessage());
        }

        int updatedRecord = emailRecordMapper.updateById(emailRecord);
        if (updatedRecord <= 0) {
            throw new BizException(ErrorCode.EMAIL_RECORD_SAVE_FAILED, "邮件发送记录更新失败");
        }

        task.setUpdatedAt(LocalDateTime.now());
        meetingTaskMapper.updateById(task);

        return SendMeetingEmailResponse.builder()
                .emailRecordId(emailRecord.getId())
                .taskId(taskId)
                .sendStatus(emailRecord.getSendStatus())
                .sentAt(emailRecord.getSentAt() == null ? null : emailRecord.getSentAt().toString())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTask(String taskId) {
        MeetingTask task = getTaskOrThrow(taskId);
        int deleted = meetingTaskMapper.deleteById(taskId);
        if (deleted <= 0) {
            throw new BizException(ErrorCode.TASK_UPDATE_FAILED, "删除会议任务失败");
        }

        deleteTaskAudioFileIfExists(task.getAudioFilePath());
    }

    @Override
    public SearchMeetingSegmentsResponse searchMeetingSegments(String taskId, String query, Integer topK) {
        log.info("会议分段检索, taskId={}, topK={}", taskId, topK);
        MeetingTask task = getTaskOrThrow(taskId);
        if (query == null || query.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "query 不能为空");
        }

        int validTopK = topK == null ? 5 : Math.max(1, Math.min(topK, 20));
        float[] queryEmbedding = ragService.embed(query.trim());
        String vectorLiteral = toVectorLiteral(queryEmbedding);

        List<MeetingSegment> rows = meetingSegmentMapper.similaritySearchByTask(task.getId(), vectorLiteral, validTopK);
        List<MeetingSegmentSearchItem> items = new ArrayList<>();
        for (MeetingSegment row : rows) {
            items.add(MeetingSegmentSearchItem.builder()
                    .segmentId(row.getId())
                    .segmentIndex(row.getSegmentIndex())
                    .content(row.getContent())
                    .metadata(row.getMetadata())
                    .build());
        }

        return SearchMeetingSegmentsResponse.builder()
                .taskId(taskId)
                .query(query)
                .topK(validTopK)
                .segments(items.toArray(new MeetingSegmentSearchItem[0]))
                .build();
    }

    private MeetingTask getTaskOrThrow(String taskId) {
        MeetingTask task = meetingTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.TASK_NOT_FOUND, "会议任务不存在: " + taskId);
        }
        return task;
    }

    private void validateAudioFile(MultipartFile audioFile) {
        if (audioFile == null || audioFile.isEmpty()) {
            throw new BizException(ErrorCode.AUDIO_FILE_INVALID, "音频文件不能为空");
        }
        if (audioFile.getSize() > MAX_AUDIO_SIZE) {
            throw new BizException(ErrorCode.AUDIO_FILE_INVALID, "音频文件大小不能超过200MB");
        }

        String ext = getFileType(audioFile.getOriginalFilename());
        if (!"mp3".equals(ext) && !"wav".equals(ext) && !"m4a".equals(ext)) {
            throw new BizException(ErrorCode.AUDIO_FILE_INVALID, "仅支持 mp3/wav/m4a 格式");
        }
    }

    private String saveAudioFile(String taskId, String ext, MultipartFile audioFile) {
        try {
            Path taskDir = Paths.get(meetingStoragePath, taskId);
            Files.createDirectories(taskDir);

            String filename = UUID.randomUUID() + "." + ext;
            Path target = taskDir.resolve(filename);
            Files.copy(audioFile.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return Paths.get(taskId, filename).toString().replace("\\", "/");
        } catch (IOException e) {
            throw new BizException(ErrorCode.AUDIO_FILE_SAVE_FAILED, "音频文件保存失败: " + e.getMessage());
        }
    }

    private String getFileType(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "unknown";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    private String createTaskId() {
        return UUID.randomUUID().toString();
    }

    private void deleteTaskAudioFileIfExists(String audioFilePath) {
        if (audioFilePath == null || audioFilePath.isBlank()) {
            return;
        }
        try {
            Path filePath = Paths.get(meetingStoragePath).resolve(audioFilePath).normalize();
            Files.deleteIfExists(filePath);

            Path current = filePath.getParent();
            Path storageBasePath = Paths.get(meetingStoragePath).toAbsolutePath().normalize();
            while (current != null && current.startsWith(storageBasePath)) {
                try (var children = Files.list(current)) {
                    if (children.findAny().isPresent()) {
                        break;
                    }
                }
                Files.deleteIfExists(current);
                current = current.getParent();
            }
        } catch (IOException e) {
            log.warn("删除会议音频文件失败, path={}", audioFilePath, e);
        }
    }

    private void moveTaskStatus(MeetingTask task, String targetStatus) {
        task.setStatus(targetStatus);
        task.setUpdatedAt(LocalDateTime.now());
        int updated = meetingTaskMapper.updateById(task);
        if (updated <= 0) {
            throw new BizException(ErrorCode.TASK_UPDATE_FAILED, "任务状态更新失败: " + targetStatus);
        }
    }

    private void runGenerateSummaryPipeline(String taskId, String language) {
        log.info("开始异步生成会议纪要, taskId={}", taskId);
        MeetingTask task = getTaskOrThrow(taskId);
        try {
            String transcriptText = transcribeWithRetry(task);

            task.setTranscriptText(transcriptText);
            moveTaskStatus(task, "TRANSCRIBED");
            try {
                upsertMeetingSegments(task, transcriptText);
            } catch (Exception ragException) {
                log.warn("会议分段向量化失败，跳过RAG入库并继续生成纪要, taskId={}", taskId, ragException);
            }

            moveTaskStatus(task, "GENERATING_SUMMARY");
            String generatedSummary = meetingSummaryProvider.generateSummary(task.getTitle(), transcriptText, language);

            task.setGeneratedSummary(generatedSummary);
            task.setEditedSummary(generatedSummary);
            task.setFailReason(null);
            moveTaskStatus(task, "PENDING_EDIT");
            log.info("会议纪要生成完成, taskId={}", taskId);
        } catch (Exception e) {
            handleGenerateFailure(taskId, e);
        }
    }

    private Throwable unwrapAsyncException(Throwable throwable) {
        if (throwable == null) {
            return null;
        }
        Throwable current = throwable;
        while (current.getCause() != null
                && (current instanceof java.util.concurrent.CompletionException
                || current instanceof java.util.concurrent.ExecutionException)) {
            current = current.getCause();
        }
        return current;
    }

    private void handleGenerateFailure(String taskId, Throwable throwable) {
        MeetingTask failedTask = getTaskOrThrow(taskId);
        String reason;
        if (throwable instanceof TimeoutException) {
            reason = "纪要生成超时";
        } else if (throwable instanceof Exception e) {
            reason = buildFailReason(e);
        } else if (throwable != null && throwable.getMessage() != null) {
            reason = throwable.getMessage();
        } else {
            reason = "纪要生成失败";
        }

        failedTask.setFailReason(reason);
        moveTaskStatus(failedTask, "FAILED");
        log.error("会议纪要生成失败, taskId={}, reason={}", taskId, reason, throwable);
    }

    private void upsertMeetingSegments(MeetingTask task, String transcriptText) {
        List<String> segments = splitTranscript(transcriptText, SEGMENT_MAX_LENGTH);
        meetingSegmentMapper.deleteByMeetingTaskId(task.getId());
        if (segments.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        List<MeetingSegment> rows = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            String segmentContent = segments.get(i);
            float[] embedding = ragService.embed(segmentContent);
            rows.add(MeetingSegment.builder()
                    .id(createTaskId())
                    .meetingTaskId(task.getId())
                    .segmentIndex(i)
                    .content(segmentContent)
                    .metadata("{\"source\":\"transcript\",\"segmentIndex\":" + i + "}")
                    .embedding(embedding)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        }

        int inserted = meetingSegmentMapper.batchInsert(rows);
        if (inserted <= 0) {
            throw new BizException(ErrorCode.TASK_UPDATE_FAILED, "会议分段向量入库失败");
        }
    }

    private List<String> splitTranscript(String transcriptText, int maxLength) {
        List<String> segments = new ArrayList<>();
        if (transcriptText == null || transcriptText.isBlank()) {
            return segments;
        }

        String normalized = transcriptText.replace("\r\n", "\n").trim();
        if (normalized.isBlank()) {
            return segments;
        }

        String[] paragraphs = normalized.split("\\n+");
        StringBuilder current = new StringBuilder();
        for (String paragraph : paragraphs) {
            String p = paragraph.trim();
            if (p.isEmpty()) {
                continue;
            }

            if (p.length() > maxLength) {
                if (current.length() > 0) {
                    segments.add(current.toString());
                    current.setLength(0);
                }
                int start = 0;
                while (start < p.length()) {
                    int end = Math.min(start + maxLength, p.length());
                    segments.add(p.substring(start, end));
                    start = end;
                }
                continue;
            }

            if (current.length() == 0) {
                current.append(p);
                continue;
            }

            if (current.length() + 1 + p.length() <= maxLength) {
                current.append('\n').append(p);
            } else {
                segments.add(current.toString());
                current.setLength(0);
                current.append(p);
            }
        }

        if (current.length() > 0) {
            segments.add(current.toString());
        }
        return segments;
    }

    private String buildFailReason(Exception e) {
        if (e instanceof AsrProviderException) {
            return "ASR 转写失败: " + e.getMessage();
        }
        if (e instanceof BizException bizException) {
            return bizException.getMessage();
        }
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            message = e.getClass().getSimpleName();
        }
        return "纪要生成失败: " + message;
    }

    private void assertGenerateSummaryIdempotency(MeetingTask task) {
        String status = task.getStatus();
        if ("TRANSCRIBING".equals(status) || "GENERATING_SUMMARY".equals(status)) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION, "任务正在处理中，请稍后重试");
        }
    }

    private String transcribeWithRetry(MeetingTask task) {
        int maxRetries = Math.max(0, meetingAsrProperties.getMaxRetries());
        long backoff = Math.max(0L, meetingAsrProperties.getInitialBackoffMillis());

        AsrProviderException lastRetryableException = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                return meetingAsrProvider.transcribe(task);
            } catch (AsrProviderException e) {
                if (!e.isRetryable()) {
                    throw e;
                }
                lastRetryableException = e;
                if (attempt == maxRetries) {
                    break;
                }
                sleepBackoff(task.getId(), attempt + 1, backoff);
                backoff = nextBackoff(backoff);
            }
        }

        if (lastRetryableException != null) {
            throw new AsrProviderException(
                    "ASR 转写在重试 " + maxRetries + " 次后仍失败: " + lastRetryableException.getMessage(),
                    true,
                    lastRetryableException
            );
        }
        throw new AsrProviderException("ASR 转写失败");
    }

    private void sleepBackoff(String taskId, int retryIndex, long backoffMillis) {
        if (backoffMillis <= 0L) {
            return;
        }
        log.info("ASR 重试退避, taskId={}, retryIndex={}, backoffMillis={}", taskId, retryIndex, backoffMillis);
        try {
            Thread.sleep(backoffMillis);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            throw new AsrProviderException("ASR 重试被中断", true, interruptedException);
        }
    }

    private long nextBackoff(long currentBackoffMillis) {
        if (currentBackoffMillis <= 0L) {
            return 0L;
        }
        long maxBackoff = Math.max(0L, meetingAsrProperties.getMaxBackoffMillis());
        double multiplier = meetingAsrProperties.getBackoffMultiplier() <= 0
                ? 1.0
                : meetingAsrProperties.getBackoffMultiplier();
        long grown = (long) (currentBackoffMillis * multiplier);
        if (grown < 0) {
            grown = maxBackoff;
        }
        return maxBackoff == 0L ? grown : Math.min(grown, maxBackoff);
    }

    private String toVectorLiteral(float[] vector) {
        if (vector == null || vector.length == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "query embedding 为空");
        }
        StringBuilder builder = new StringBuilder();
        builder.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(vector[i]);
        }
        builder.append(']');
        return builder.toString();
    }
}
