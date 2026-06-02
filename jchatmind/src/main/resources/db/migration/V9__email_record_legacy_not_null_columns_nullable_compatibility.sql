DO $$
DECLARE
    col RECORD;
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.tables
        WHERE table_schema = 'public'
          AND table_name = 'email_record'
    ) THEN
        -- 仅保留当前代码实际依赖字段为必填，其余历史遗留字段统一放宽为空，避免插入失败。
        FOR col IN
            SELECT column_name
            FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'email_record'
              AND is_nullable = 'NO'
              AND column_name NOT IN ('id', 'meeting_task_id', 'recipients', 'subject', 'send_status', 'created_at', 'updated_at')
        LOOP
            EXECUTE format(
                'ALTER TABLE public.email_record ALTER COLUMN %I DROP NOT NULL',
                col.column_name
            );
        END LOOP;

        -- 对齐目标表约束（避免历史库被改乱）
        ALTER TABLE public.email_record
            ALTER COLUMN id SET NOT NULL,
            ALTER COLUMN meeting_task_id SET NOT NULL,
            ALTER COLUMN recipients SET NOT NULL,
            ALTER COLUMN subject SET NOT NULL,
            ALTER COLUMN send_status SET NOT NULL,
            ALTER COLUMN created_at SET DEFAULT NOW(),
            ALTER COLUMN updated_at SET DEFAULT NOW(),
            ALTER COLUMN created_at SET NOT NULL,
            ALTER COLUMN updated_at SET NOT NULL;
    END IF;
END $$;
