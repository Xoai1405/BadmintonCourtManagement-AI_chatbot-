ALTER TABLE courts
    ADD COLUMN status_start_at TIMESTAMP NULL,
    ADD COLUMN status_end_at TIMESTAMP NULL,
    ADD COLUMN indefinite_closure BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN status_reason VARCHAR(500) NULL;

ALTER TABLE courts
    ADD CONSTRAINT chk_courts_status_window
        CHECK (status_end_at IS NULL OR status_start_at IS NULL OR status_end_at > status_start_at);