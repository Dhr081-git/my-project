CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS meeting_segment (
    id UUID PRIMARY KEY,
    meeting_task_id UUID NOT NULL REFERENCES meeting_task(id) ON DELETE CASCADE,
    segment_index INTEGER NOT NULL,
    content TEXT NOT NULL,
    metadata JSONB,
    embedding VECTOR(1024) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_meeting_segment_task_index
ON meeting_segment (meeting_task_id, segment_index);

CREATE INDEX IF NOT EXISTS idx_meeting_segment_embedding
ON meeting_segment
USING ivfflat (embedding vector_l2_ops)
WITH (lists = 100);
