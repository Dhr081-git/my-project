package com.kama.jchatmind.service.impl;

import com.kama.jchatmind.model.response.SchemaSelfCheckResponse;
import com.kama.jchatmind.service.SchemaSelfCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SchemaSelfCheckServiceImpl implements SchemaSelfCheckService {

    private static final Map<String, List<String>> REQUIRED_SCHEMA = Map.ofEntries(
            Map.entry("agent", List.of("id", "name", "description", "system_prompt", "model", "allowed_tools", "allowed_kbs", "chat_options", "created_at", "updated_at")),
            Map.entry("chat_session", List.of("id", "agent_id", "title", "metadata", "created_at", "updated_at")),
            Map.entry("chat_message", List.of("id", "session_id", "role", "content", "metadata", "created_at", "updated_at")),
            Map.entry("knowledge_base", List.of("id", "name", "description", "metadata", "created_at", "updated_at")),
            Map.entry("document", List.of("id", "kb_id", "filename", "filetype", "size", "metadata", "created_at", "updated_at")),
            Map.entry("chunk_bge_m3", List.of("id", "kb_id", "doc_id", "content", "metadata", "embedding", "created_at", "updated_at")),
            Map.entry("meeting_task", List.of("id", "title", "audio_file_path", "audio_format", "audio_size", "status", "transcript_text", "generated_summary", "edited_summary", "fail_reason", "created_at", "updated_at")),
            Map.entry("email_record", List.of("id", "meeting_task_id", "recipients", "cc", "subject", "content_snapshot", "send_status", "error_message", "sent_at", "created_at", "updated_at")),
            Map.entry("meeting_segment", List.of("id", "meeting_task_id", "segment_index", "content", "metadata", "embedding", "created_at", "updated_at"))
    );

    private final JdbcTemplate jdbcTemplate;

    @Override
    public SchemaSelfCheckResponse check() {
        List<String> missingTables = new ArrayList<>();
        List<String> missingColumns = new ArrayList<>();

        for (Map.Entry<String, List<String>> entry : REQUIRED_SCHEMA.entrySet()) {
            String table = entry.getKey();
            if (!tableExists(table)) {
                missingTables.add(table);
                continue;
            }

            for (String column : entry.getValue()) {
                if (!columnExists(table, column)) {
                    missingColumns.add(table + "." + column);
                }
            }
        }

        return SchemaSelfCheckResponse.builder()
                .ready(missingTables.isEmpty() && missingColumns.isEmpty())
                .missingTables(missingTables)
                .missingColumns(missingColumns)
                .build();
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(1)
                FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name = ?
                """,
                Integer.class,
                tableName
        );
        return count != null && count > 0;
    }

    private boolean columnExists(String tableName, String columnName) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(1)
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """,
                Integer.class,
                tableName,
                columnName
        );
        return count != null && count > 0;
    }
}
