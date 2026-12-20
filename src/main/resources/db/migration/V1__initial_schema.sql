CREATE TABLE tenant (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    api_key_hash VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE member (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id),
    mbr_id VARCHAR(100) NOT NULL,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    sex VARCHAR(20),
    birth_year INTEGER,
    preferred_language VARCHAR(20),
    phone VARCHAR(50),
    care_manager VARCHAR(100),
    risk_level VARCHAR(20),
    last_contact_at TIMESTAMPTZ,
    last_contact_outcome VARCHAR(50),
    enrollment_status VARCHAR(20),
    phone_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    sms_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    do_not_contact BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_member_tenant_mbrid UNIQUE (tenant_id, mbr_id)
);

CREATE TABLE member_quality_gap (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id),
    member_id UUID NOT NULL REFERENCES member(id),
    measure_code VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_gap_tenant_member_measure UNIQUE (tenant_id, member_id, measure_code)
);

CREATE TABLE claim (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id),
    member_id UUID NOT NULL REFERENCES member(id),
    claim_fingerprint VARCHAR(64) NOT NULL,
    code VARCHAR(50) NOT NULL,
    service_date DATE NOT NULL,
    received_date DATE NOT NULL,
    note VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_claim_tenant_fingerprint UNIQUE (tenant_id, claim_fingerprint)
);

CREATE TABLE ingestion_batch (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id),
    source_type VARCHAR(30) NOT NULL,
    file_checksum VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    total_records INTEGER NOT NULL DEFAULT 0,
    processed_records INTEGER NOT NULL DEFAULT 0,
    failed_records INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    error_summary TEXT,
    CONSTRAINT uq_batch_tenant_source_checksum UNIQUE (tenant_id, source_type, file_checksum)
);

CREATE TABLE contact_outcome (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenant(id),
    member_id UUID NOT NULL REFERENCES member(id),
    idempotency_key VARCHAR(255) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    outcome VARCHAR(30) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_outcome_tenant_key UNIQUE (tenant_id, idempotency_key)
);

CREATE INDEX idx_member_tenant_mbrid ON member(tenant_id, mbr_id);
CREATE INDEX idx_member_tenant_care_manager ON member(tenant_id, care_manager);
CREATE INDEX idx_member_tenant_risk ON member(tenant_id, risk_level);
CREATE INDEX idx_member_tenant_enrollment ON member(tenant_id, enrollment_status);
CREATE INDEX idx_gap_tenant_member_measure ON member_quality_gap(tenant_id, member_id, measure_code);
CREATE INDEX idx_claim_tenant_received ON claim(tenant_id, received_date);
