INSERT INTO tenant (id, name, api_key_hash, created_at, updated_at)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'Cedar Ridge',
    'dev-local-key',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;
