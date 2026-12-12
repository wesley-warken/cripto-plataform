-- V073: Platform Deep Chart Analysis (owner_id + FORCE ROW LEVEL SECURITY)

CREATE TABLE pl_deep_chart_analysis (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                UUID         NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001',
    status                  VARCHAR(36)  NOT NULL CHECK (status IN (
        'UPLOADED', 'VALIDATING', 'PROCESSING', 'COMPLETED', 'COMPLETED_PARTIAL_NO_SCALE',
        'REJECTED_NOT_CHART', 'REJECTED_UNREADABLE', 'FAILED_AI_QUOTA', 'FAILED_PROVIDER'
    )),
    sanitized_image_key     UUID         NOT NULL UNIQUE,
    detected_original_mime  VARCHAR(64)  NOT NULL CHECK (detected_original_mime IN ('image/png', 'image/jpeg', 'image/webp')),
    sanitized_mime_type     VARCHAR(32)  NOT NULL CHECK (sanitized_mime_type IN ('image/png', 'image/jpeg')),
    sanitized_size_bytes    BIGINT       NOT NULL CHECK (sanitized_size_bytes > 0 AND sanitized_size_bytes <= 10485760),
    image_width             INTEGER      NOT NULL CHECK (image_width BETWEEN 100 AND 2048),
    image_height            INTEGER      NOT NULL CHECK (image_height BETWEEN 100 AND 2048),
    market_hint             VARCHAR(16)  NOT NULL DEFAULT 'AUTO' CHECK (market_hint IN ('AUTO', 'CRYPTO', 'STOCK')),
    detected_symbol         VARCHAR(32)  NULL,
    detected_timeframe      VARCHAR(24)  NULL,
    price_scale_detected    BOOLEAN      NOT NULL DEFAULT FALSE,
    predominant_trend       VARCHAR(32)  NULL CHECK (predominant_trend IS NULL OR predominant_trend IN ('BULLISH', 'BEARISH', 'SIDEWAYS', 'INCONCLUSIVE')),
    observed_patterns       JSONB        NOT NULL DEFAULT '[]'::jsonb,
    support_regions         JSONB        NOT NULL DEFAULT '[]'::jsonb,
    resistance_regions      JSONB        NOT NULL DEFAULT '[]'::jsonb,
    technical_summary       TEXT         NULL,
    partial_scale_notice    VARCHAR(400) NULL,
    failure_code            VARCHAR(48)  NULL,
    failure_guidance        VARCHAR(500) NULL,
    non_advisory_disclaimer TEXT         NOT NULL,
    ai_provider_used        VARCHAR(32)  NULL CHECK (ai_provider_used IS NULL OR ai_provider_used IN ('GEMINI_FREE', 'OLLAMA_LOCAL')),
    ai_model_used           VARCHAR(80)  NULL,
    processing_duration_ms  INTEGER      NULL CHECK (processing_duration_ms IS NULL OR processing_duration_ms >= 0),
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_pl_deep_chart_owner_created
    ON pl_deep_chart_analysis (owner_id, created_at DESC);

ALTER TABLE pl_deep_chart_analysis ENABLE ROW LEVEL SECURITY;
ALTER TABLE pl_deep_chart_analysis FORCE ROW LEVEL SECURITY;

CREATE POLICY owner_access ON pl_deep_chart_analysis
    AS PERMISSIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

CREATE POLICY owner_isolation ON pl_deep_chart_analysis
    AS RESTRICTIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());

GRANT SELECT, INSERT, UPDATE, DELETE ON pl_deep_chart_analysis TO app_user;
