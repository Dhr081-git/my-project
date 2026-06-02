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
        FOR col IN
            SELECT column_name
            FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'meeting_task'
              AND is_nullable = 'NO'
              AND column_name NOT IN ('id', 'title', 'status', 'created_at', 'updated_at')
        LOOP
            EXECUTE format(
                'ALTER TABLE public.meeting_task ALTER COLUMN %I DROP NOT NULL',
                col.column_name
            );
        END LOOP;
    END IF;
END $$;
