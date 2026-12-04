-- Add frozen_at and frozen_by columns for account freeze functionality

ALTER TABLE accounts
    ADD COLUMN frozen_at TIMESTAMP(6) NULL,
    ADD COLUMN frozen_by BIGINT NULL;