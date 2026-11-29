-- Change audit_logs.entity_id from BIGINT to VARCHAR(255) to support UUIDs

ALTER TABLE audit_logs
    MODIFY COLUMN entity_id VARCHAR(255) NOT NULL;