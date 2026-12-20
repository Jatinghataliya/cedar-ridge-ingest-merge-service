ALTER TABLE member
    ADD CONSTRAINT uq_member_id_tenant UNIQUE (id, tenant_id),
    ADD CONSTRAINT ck_member_mbr_id CHECK (btrim(mbr_id) <> '' AND mbr_id = btrim(mbr_id)),
    ADD CONSTRAINT ck_member_risk_level CHECK (
        risk_level IS NULL OR risk_level IN ('Very High', 'High', 'Moderate', 'Low')
    ),
    ADD CONSTRAINT ck_member_enrollment_status CHECK (
        enrollment_status IS NULL OR enrollment_status IN ('active', 'pending', 'deceased')
    ),
    ADD CONSTRAINT ck_member_birth_year CHECK (
        birth_year IS NULL OR (birth_year BETWEEN 1900 AND 2100)
    );

ALTER TABLE member_quality_gap
    ADD CONSTRAINT ck_gap_measure_code CHECK (measure_code IN ('CBP', 'BCS-E', 'EED')),
    ADD CONSTRAINT ck_gap_status CHECK (status IN ('OPEN', 'CLOSED')),
    ADD CONSTRAINT fk_gap_tenant_member
        FOREIGN KEY (tenant_id, member_id) REFERENCES member(tenant_id, id);

ALTER TABLE claim
    ADD CONSTRAINT ck_claim_fingerprint CHECK (
        length(claim_fingerprint) = 64
        AND claim_fingerprint ~ '^[0-9a-f]{64}$'
    ),
    ADD CONSTRAINT ck_claim_code CHECK (btrim(code) <> ''),
    ADD CONSTRAINT ck_claim_note CHECK (note IN ('closes_gap', 'informational')),
    ADD CONSTRAINT ck_claim_dates CHECK (received_date >= service_date),
    ADD CONSTRAINT fk_claim_tenant_member
        FOREIGN KEY (tenant_id, member_id) REFERENCES member(tenant_id, id);

ALTER TABLE ingestion_batch
    ADD CONSTRAINT ck_batch_source_type CHECK (source_type IN ('MEMBERS', 'CLAIMS')),
    ADD CONSTRAINT ck_batch_status CHECK (status IN ('PROCESSING', 'SUCCESS', 'FAILED')),
    ADD CONSTRAINT ck_batch_checksum CHECK (
        length(file_checksum) = 64
        AND file_checksum ~ '^[0-9a-f]{64}$'
    ),
    ADD CONSTRAINT ck_batch_counts CHECK (
        total_records >= 0
        AND processed_records >= 0
        AND failed_records >= 0
        AND processed_records + failed_records <= total_records
    ),
    ADD CONSTRAINT ck_batch_completion CHECK (
        (status = 'PROCESSING' AND completed_at IS NULL)
        OR (status IN ('SUCCESS', 'FAILED') AND completed_at IS NOT NULL)
    );

ALTER TABLE contact_outcome
    ADD CONSTRAINT ck_outcome_channel CHECK (channel IN ('PHONE', 'SMS')),
    ADD CONSTRAINT ck_outcome_value CHECK (
        outcome IN ('REACHED', 'WRONG_NUMBER', 'VOICEMAIL', 'NO_ANSWER')
    ),
    ADD CONSTRAINT ck_outcome_idempotency_key CHECK (btrim(idempotency_key) <> ''),
    ADD CONSTRAINT fk_outcome_tenant_member
        FOREIGN KEY (tenant_id, member_id) REFERENCES member(tenant_id, id);

CREATE INDEX idx_member_tenant_name
    ON member(tenant_id, last_name, first_name);
CREATE INDEX idx_gap_tenant_status_member
    ON member_quality_gap(tenant_id, status, member_id);
CREATE INDEX idx_claim_tenant_member_received
    ON claim(tenant_id, member_id, received_date);
