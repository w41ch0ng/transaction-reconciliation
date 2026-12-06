ALTER TABLE integration_sources
    ADD COLUMN api_key_hash VARCHAR(64);

UPDATE integration_sources
SET api_key_hash = encode(sha256(gen_random_uuid()::text::bytea), 'hex')
WHERE api_key_hash IS NULL;

ALTER TABLE integration_sources
    ALTER COLUMN api_key_hash SET NOT NULL;
