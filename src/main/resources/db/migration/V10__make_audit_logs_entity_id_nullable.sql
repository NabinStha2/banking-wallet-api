-- Make audit_logs.entity_id nullable to support actions without entity references (e.g., LOGIN_SUCCESS, LOGIN_FAILED)

ALTER TABLE audit_logs
    MODIFY COLUMN entity_id VARCHAR(255) NULL;