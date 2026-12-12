-- V005: Shared Data Source Telemetry Status

CREATE TABLE sh_data_source_status (
    source_key           VARCHAR(48)  PRIMARY KEY,
    domain_owner         VARCHAR(32)  NOT NULL CHECK (domain_owner IN ('SHARED', 'RADAR', 'STOCKS', 'BUBBLE', 'PLATFORM')),
    status               VARCHAR(32)  NOT NULL CHECK (status IN ('OPERATIONAL', 'DEGRADED', 'RATE_LIMITED', 'UNAVAILABLE', 'DISABLED')),
    last_success_at      TIMESTAMPTZ  NULL,
    last_attempt_at      TIMESTAMPTZ  NULL,
    next_retry_at        TIMESTAMPTZ  NULL,
    consecutive_failures INTEGER      NOT NULL DEFAULT 0 CHECK (consecutive_failures >= 0),
    detail_message       VARCHAR(400) NULL,
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

GRANT SELECT, INSERT, UPDATE, DELETE ON sh_data_source_status TO app_user;
