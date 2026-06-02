DO $$
DECLARE
    meeting_task_id_type TEXT;
    email_task_id_type TEXT;
    email_meeting_id_type TEXT;
    segment_task_id_type TEXT;
    fk_record RECORD;
BEGIN
    SELECT data_type INTO meeting_task_id_type
    FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'id';

    IF meeting_task_id_type = 'bigint' THEN
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_task' AND column_name = 'id_v4'
        ) THEN
            ALTER TABLE meeting_task ADD COLUMN id_v4 UUID;
        END IF;

        UPDATE meeting_task
        SET id_v4 = COALESCE(id_v4, gen_random_uuid())
        WHERE id_v4 IS NULL;

        IF EXISTS (
            SELECT 1 FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name = 'email_record'
        ) THEN
            SELECT data_type INTO email_task_id_type
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_task_id';

            SELECT data_type INTO email_meeting_id_type
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_id';

            IF email_task_id_type = 'bigint' OR email_meeting_id_type = 'bigint' THEN
                IF NOT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_task_id_v4'
                ) THEN
                    ALTER TABLE email_record ADD COLUMN meeting_task_id_v4 UUID;
                END IF;

                IF email_task_id_type = 'bigint' THEN
                    UPDATE email_record er
                    SET meeting_task_id_v4 = mt.id_v4
                    FROM meeting_task mt
                    WHERE er.meeting_task_id_v4 IS NULL
                      AND er.meeting_task_id IS NOT NULL
                      AND er.meeting_task_id = mt.id;
                ELSIF email_meeting_id_type = 'bigint' THEN
                    UPDATE email_record er
                    SET meeting_task_id_v4 = mt.id_v4
                    FROM meeting_task mt
                    WHERE er.meeting_task_id_v4 IS NULL
                      AND er.meeting_id IS NOT NULL
                      AND er.meeting_id = mt.id;
                END IF;
            END IF;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name = 'meeting_segment'
        ) THEN
            SELECT data_type INTO segment_task_id_type
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_segment' AND column_name = 'meeting_task_id';

            IF segment_task_id_type = 'bigint' THEN
                IF NOT EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'meeting_segment' AND column_name = 'meeting_task_id_v4'
                ) THEN
                    ALTER TABLE meeting_segment ADD COLUMN meeting_task_id_v4 UUID;
                END IF;

                UPDATE meeting_segment ms
                SET meeting_task_id_v4 = mt.id_v4
                FROM meeting_task mt
                WHERE ms.meeting_task_id_v4 IS NULL
                  AND ms.meeting_task_id IS NOT NULL
                  AND ms.meeting_task_id = mt.id;
            END IF;
        END IF;

        FOR fk_record IN
            SELECT con.conname AS constraint_name,
                   rel_t.relname AS table_name
            FROM pg_constraint con
            JOIN pg_class rel_t ON rel_t.oid = con.conrelid
            JOIN pg_namespace nsp_t ON nsp_t.oid = rel_t.relnamespace
            JOIN pg_class rel_r ON rel_r.oid = con.confrelid
            JOIN pg_namespace nsp_r ON nsp_r.oid = rel_r.relnamespace
            WHERE con.contype = 'f'
              AND nsp_r.nspname = 'public'
              AND rel_r.relname = 'meeting_task'
              AND nsp_t.nspname = 'public'
        LOOP
            EXECUTE format('ALTER TABLE %I.%I DROP CONSTRAINT IF EXISTS %I', 'public', fk_record.table_name, fk_record.constraint_name);
        END LOOP;

        ALTER TABLE meeting_task DROP CONSTRAINT IF EXISTS meeting_task_pkey;
        ALTER TABLE meeting_task DROP COLUMN id;
        ALTER TABLE meeting_task RENAME COLUMN id_v4 TO id;
        ALTER TABLE meeting_task ALTER COLUMN id SET NOT NULL;
        ALTER TABLE meeting_task ADD CONSTRAINT meeting_task_pkey PRIMARY KEY (id);

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'email_record' AND column_name = 'meeting_task_id_v4'
        ) THEN
            ALTER TABLE email_record DROP COLUMN IF EXISTS meeting_task_id;
            ALTER TABLE email_record DROP COLUMN IF EXISTS meeting_id;
            ALTER TABLE email_record RENAME COLUMN meeting_task_id_v4 TO meeting_task_id;
            ALTER TABLE email_record ALTER COLUMN meeting_task_id SET NOT NULL;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'meeting_segment' AND column_name = 'meeting_task_id_v4'
        ) THEN
            ALTER TABLE meeting_segment DROP COLUMN IF EXISTS meeting_task_id;
            ALTER TABLE meeting_segment RENAME COLUMN meeting_task_id_v4 TO meeting_task_id;
            ALTER TABLE meeting_segment ALTER COLUMN meeting_task_id SET NOT NULL;
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name = 'email_record'
        ) THEN
            ALTER TABLE email_record DROP CONSTRAINT IF EXISTS email_record_meeting_task_id_fkey;
            ALTER TABLE email_record ADD CONSTRAINT email_record_meeting_task_id_fkey
                FOREIGN KEY (meeting_task_id) REFERENCES meeting_task(id) ON DELETE CASCADE;

            CREATE INDEX IF NOT EXISTS idx_email_record_task_created_at
                ON email_record (meeting_task_id, created_at DESC);
        END IF;

        IF EXISTS (
            SELECT 1 FROM information_schema.tables
            WHERE table_schema = 'public' AND table_name = 'meeting_segment'
        ) THEN
            ALTER TABLE meeting_segment DROP CONSTRAINT IF EXISTS meeting_segment_meeting_task_id_fkey;
            ALTER TABLE meeting_segment ADD CONSTRAINT meeting_segment_meeting_task_id_fkey
                FOREIGN KEY (meeting_task_id) REFERENCES meeting_task(id) ON DELETE CASCADE;

            CREATE UNIQUE INDEX IF NOT EXISTS uk_meeting_segment_task_index
                ON meeting_segment (meeting_task_id, segment_index);
        END IF;
    END IF;
END $$;
