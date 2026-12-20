UPDATE tenant
SET api_key_hash = '3700285e3c8496a57e45eb1ccd43f2424852788576961320fbb31f86f17edb61'
WHERE api_key_hash = 'dev-local-key';

ALTER TABLE tenant
    ALTER COLUMN api_key_hash SET NOT NULL,
    ADD CONSTRAINT uq_tenant_api_key_hash UNIQUE (api_key_hash);
