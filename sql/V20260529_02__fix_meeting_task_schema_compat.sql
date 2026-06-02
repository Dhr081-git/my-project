-- 修复历史版本 meeting_task 字段缺失问题
-- 执行方式：连接 jchatmind 数据库后执行本文件

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = 'public' AND table_name = 'meeting_task'
    ) THEN
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_file_path'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN audio_file_path TEXT;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_path'
        ) THEN
            UPDATE meeting_task
            SET audio_file_path = COALESCE(audio_file_path, audio_path)
            WHERE audio_path IS NOT NULL;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_format'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN audio_format VARCHAR(16);
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_size'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN audio_size BIGINT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'transcript_text'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN transcript_text TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'generated_summary'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN generated_summary TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'edited_summary'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN edited_summary TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'fail_reason'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN fail_reason TEXT;
        END IF;
    END IF;
END $$;
