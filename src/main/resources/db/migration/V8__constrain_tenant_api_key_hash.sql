ALTER TABLE tenant
    ALTER COLUMN api_key_hash TYPE VARCHAR(64),
    ADD CONSTRAINT ck_tenant_api_key_hash CHECK (api_key_hash ~ '^[0-9a-f]{64}$');
