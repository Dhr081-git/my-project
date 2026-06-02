DO $$
DECLARE
    col RECORD;
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE table_schema = 'public'
          AND table_name = 'meeting_task'
    ) THEN
        -- 1) 补齐目标字段（缺失时新增）
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_file_path'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN audio_file_path TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_format'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN audio_format VARCHAR(16);
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'audio_size'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN audio_size BIGINT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'transcript_text'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN transcript_text TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'generated_summary'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN generated_summary TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'edited_summary'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN edited_summary TEXT;
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'fail_reason'
        ) THEN
            ALTER TABLE public.meeting_task ADD COLUMN fail_reason TEXT;
        END IF;

        -- 2) 必填字段数据兜底，避免 SET NOT NULL 失败
        UPDATE public.meeting_task
        SET title = COALESCE(title, '未命名会议')
        WHERE title IS NULL;

        UPDATE public.meeting_task
        SET status = COALESCE(status, 'UPLOADED')
        WHERE status IS NULL;

        UPDATE public.meeting_task
        SET created_at = COALESCE(created_at, NOW())
        WHERE created_at IS NULL;

        UPDATE public.meeting_task
        SET updated_at = COALESCE(updated_at, NOW())
        WHERE updated_at IS NULL;

        -- 3) 对齐约束和默认值
        ALTER TABLE public.meeting_task
            ALTER COLUMN title SET NOT NULL,
            ALTER COLUMN status SET NOT NULL,
            ALTER COLUMN created_at SET DEFAULT NOW(),
            ALTER COLUMN updated_at SET DEFAULT NOW(),
            ALTER COLUMN created_at SET NOT NULL,
            ALTER COLUMN updated_at SET NOT NULL;

        -- 4) 清理遗留字段：只保留目标结构中的字段
        FOR col IN
            SELECT column_name
            FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'meeting_task'
              AND column_name NOT IN (
                  'id',
                  'title',
                  'audio_file_path',
                  'audio_format',
                  'audio_size',
                  'status',
                  'transcript_text',
                  'generated_summary',
                  'edited_summary',
                  'fail_reason',
                  'created_at',
                  'updated_at'
              )
        LOOP
            EXECUTE format('ALTER TABLE public.meeting_task DROP COLUMN IF EXISTS %I', col.column_name);
        END LOOP;

        -- 5) 索引收敛
        CREATE INDEX IF NOT EXISTS idx_meeting_task_status_updated_at
            ON public.meeting_task (status, updated_at DESC);
    END IF;
END $$;
