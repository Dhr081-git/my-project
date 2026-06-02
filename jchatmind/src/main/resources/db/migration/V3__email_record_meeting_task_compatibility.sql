DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = 'public' AND table_name = 'email_record'
    ) THEN
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_task_id'
        ) THEN
            ALTER TABLE email_record ADD COLUMN meeting_task_id UUID;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_id'
        ) THEN
            UPDATE email_record
            SET meeting_task_id = COALESCE(meeting_task_id, meeting_id)
            WHERE meeting_id IS NOT NULL;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_task_id'
        ) THEN
            CREATE INDEX IF NOT EXISTS idx_email_record_task_created_at
            ON email_record (meeting_task_id, created_at DESC);
        END IF;
    END IF;
END $$;
