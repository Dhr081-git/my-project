DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'meeting_task'
          AND column_name = 'task_no'
    ) THEN
        ALTER TABLE meeting_task
            ALTER COLUMN task_no DROP NOT NULL;
    END IF;
END $$;
