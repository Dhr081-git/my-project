DO $$
DECLARE
    email_id_type TEXT;
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE table_schema = 'public'
          AND table_name = 'email_record'
    ) THEN
        SELECT data_type INTO email_id_type
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'email_record'
          AND column_name = 'id';

        IF email_id_type = 'bigint' THEN
            IF NOT EXISTS (
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'email_record'
                  AND column_name = 'id_v4'
            ) THEN
                ALTER TABLE public.email_record ADD COLUMN id_v4 UUID;
            END IF;

            UPDATE public.email_record
            SET id_v4 = COALESCE(id_v4, gen_random_uuid())
            WHERE id_v4 IS NULL;

            ALTER TABLE public.email_record DROP CONSTRAINT IF EXISTS email_record_pkey;
            ALTER TABLE public.email_record DROP COLUMN id;
            ALTER TABLE public.email_record RENAME COLUMN id_v4 TO id;
            ALTER TABLE public.email_record ALTER COLUMN id SET NOT NULL;
            ALTER TABLE public.email_record ADD CONSTRAINT email_record_pkey PRIMARY KEY (id);
        END IF;

        IF EXISTS (
            SELECT 1
            FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'email_record'
              AND column_name = 'meeting_task_id'
        ) THEN
            ALTER TABLE public.email_record DROP CONSTRAINT IF EXISTS email_record_meeting_task_id_fkey;
            ALTER TABLE public.email_record ADD CONSTRAINT email_record_meeting_task_id_fkey
                FOREIGN KEY (meeting_task_id) REFERENCES public.meeting_task(id) ON DELETE CASCADE;
        END IF;

        CREATE INDEX IF NOT EXISTS idx_email_record_task_created_at
            ON public.email_record (meeting_task_id, created_at DESC);
    END IF;
END $$;
