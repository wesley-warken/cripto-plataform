-- V002: Spring Modulith 2.1.2 Transactional Outbox (event_publication v2 schema)

CREATE TABLE IF NOT EXISTS event_publication (
    id                     UUID         PRIMARY KEY,
    listener_id            VARCHAR(512) NOT NULL,
    event_type             VARCHAR(512) NOT NULL,
    serialized_event       TEXT         NOT NULL,
    publication_date       TIMESTAMPTZ  NOT NULL,
    completion_date        TIMESTAMPTZ  NULL,
    status                 VARCHAR(64)  NULL,
    completion_attempts    INTEGER      NULL,
    last_resubmission_date TIMESTAMPTZ  NULL
);

CREATE INDEX IF NOT EXISTS idx_event_publication_incomplete
    ON event_publication (completion_date)
    WHERE completion_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_event_publication_serialized_hash
    ON event_publication USING hash (serialized_event);

GRANT SELECT, INSERT, UPDATE, DELETE ON event_publication TO app_user;
