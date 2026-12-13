-- V043: Qualitative context cache (24h), earnings events, US economic calendar, and US IPOs

CREATE TABLE st_qualitative_context (
    id                      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    ticker                  VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker),
    snapshot_date           DATE        NOT NULL,
    data_fingerprint        CHAR(64)    NOT NULL,
    favor_points            JSONB       NOT NULL,
    attention_points        JSONB       NOT NULL,
    risk_points             JSONB       NOT NULL,
    generation_source       VARCHAR(24) NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK')),
    non_advisory_disclaimer TEXT        NOT NULL,
    generated_at            TIMESTAMPTZ NOT NULL,
    expires_at              TIMESTAMPTZ NOT NULL,
    UNIQUE (ticker, snapshot_date)
);

CREATE TABLE st_earnings_event (
    id                      UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    ticker                  VARCHAR(16)    NOT NULL REFERENCES st_stock_instrument(ticker),
    fiscal_quarter          VARCHAR(16)    NOT NULL,
    fiscal_year             SMALLINT       NOT NULL,
    report_date             DATE           NOT NULL,
    scheduled_at_utc        TIMESTAMPTZ    NULL,
    release_session         VARCHAR(8)     NOT NULL CHECK (release_session IN ('BMO', 'AMC', 'DMT', 'TBD')),
    status                  VARCHAR(16)    NOT NULL CHECK (status IN ('SCHEDULED', 'REPORTED')),
    eps_estimate            NUMERIC(20, 8) NULL,
    eps_actual              NUMERIC(20, 8) NULL,
    eps_surprise_pct        NUMERIC(10, 4) NULL,
    revenue_estimate_usd    NUMERIC(28, 8) NULL,
    revenue_actual_usd      NUMERIC(28, 8) NULL,
    revenue_surprise_pct    NUMERIC(10, 4) NULL,
    pre_release_close_usd   NUMERIC(20, 8) NULL,
    post_release_price_usd  NUMERIC(20, 8) NULL,
    price_reaction_pct      NUMERIC(10, 4) NULL,
    reaction_reference_type VARCHAR(16)    NOT NULL DEFAULT 'PENDING' CHECK (reaction_reference_type IN ('PENDING', 'INTRADAY_LATEST', 'CLOSE_TO_CLOSE')),
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (ticker, fiscal_quarter)
);

CREATE INDEX idx_st_earnings_report_date ON st_earnings_event (report_date ASC, ticker ASC);
CREATE INDEX idx_st_earnings_ticker_date ON st_earnings_event (ticker, report_date DESC);

CREATE TABLE st_economic_event (
    id               UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    event_key        VARCHAR(128)   NOT NULL UNIQUE,
    event_name       VARCHAR(200)   NOT NULL,
    category         VARCHAR(48)    NOT NULL,
    event_date       DATE           NOT NULL,
    scheduled_at_utc TIMESTAMPTZ    NOT NULL,
    importance_level SMALLINT       NOT NULL CHECK (importance_level BETWEEN 1 AND 3),
    status           VARCHAR(16)    NOT NULL CHECK (status IN ('SCHEDULED', 'RELEASED')),
    actual_display   VARCHAR(48)    NULL,
    actual_numeric   NUMERIC(20, 8) NULL,
    forecast_display VARCHAR(48)    NULL,
    previous_display VARCHAR(48)    NULL,
    unit_label       VARCHAR(24)    NULL,
    source_name      VARCHAR(24)    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_st_economic_date_importance ON st_economic_event (event_date ASC, scheduled_at_utc ASC);

CREATE TABLE st_ipo_event (
    id                  UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    ticker              VARCHAR(16)    NOT NULL,
    company_name        VARCHAR(180)   NOT NULL,
    exchange            VARCHAR(16)    NOT NULL,
    expected_date       DATE           NOT NULL,
    price_range_display VARCHAR(48)    NULL,
    offer_amount_usd    NUMERIC(28, 8) NULL,
    status              VARCHAR(16)    NOT NULL CHECK (status IN ('UPCOMING', 'PRICED', 'WITHDRAWN')),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (ticker, expected_date)
);

CREATE INDEX idx_st_ipo_expected_date ON st_ipo_event (expected_date ASC);

GRANT SELECT, INSERT, UPDATE, DELETE ON st_qualitative_context, st_earnings_event, st_economic_event, st_ipo_event TO app_user;
