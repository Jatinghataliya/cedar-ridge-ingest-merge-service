ALTER TABLE member
    ADD COLUMN source_system VARCHAR(100),
    ADD COLUMN source_updated_at TIMESTAMPTZ;

COMMENT ON COLUMN member.source_system IS 'Identifier of the source batch or integration that last updated the golden record.';
COMMENT ON COLUMN member.source_updated_at IS 'Timestamp of the source snapshot or merge update.';
