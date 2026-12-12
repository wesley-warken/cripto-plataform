-- V003: Shared Canonical Asset Directory and FX Rates (+ TimescaleDB hypertable)
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE sh_assets (
    id                         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    symbol                     VARCHAR(24)  NOT NULL,
    market_type                VARCHAR(16)  NOT NULL CHECK (market_type IN ('CRYPTO', 'US_STOCK', 'B3_STOCK', 'ETF', 'INDEX')),
    display_name               VARCHAR(160) NOT NULL,
    primary_quote_currency     VARCHAR(3)   NOT NULL DEFAULT 'USD' CHECK (primary_quote_currency IN ('USD', 'BRL', 'EUR')),
    available_quote_currencies TEXT[]       NOT NULL DEFAULT ARRAY['USD']::TEXT[],
    is_stablecoin              BOOLEAN      NOT NULL DEFAULT FALSE,
    market_cap_rank            INTEGER      NULL CHECK (market_cap_rank IS NULL OR market_cap_rank >= 1),
    coingecko_id               VARCHAR(120) NULL,
    binance_symbol             VARCHAR(32)  NULL,
    cik                        VARCHAR(16)  NULL,
    active                     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_sh_assets_symbol_market UNIQUE (symbol, market_type)
);

CREATE INDEX idx_sh_assets_available_quotes
    ON sh_assets USING GIN (available_quote_currencies);

CREATE INDEX idx_sh_assets_symbol_name_lower
    ON sh_assets (LOWER(symbol), LOWER(display_name));

CREATE TABLE sh_fx_rates (
    pair_code        VARCHAR(10)   PRIMARY KEY,
    rate             NUMERIC(20,8) NOT NULL CHECK (rate > 0),
    daily_change_pct NUMERIC(10,4) NULL,
    source_provider  VARCHAR(40)   NOT NULL,
    as_of            TIMESTAMPTZ   NOT NULL,
    stale            BOOLEAN       NOT NULL DEFAULT FALSE,
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE TABLE sh_fx_rate_history (
    pair_code   VARCHAR(10)   NOT NULL,
    recorded_at TIMESTAMPTZ   NOT NULL,
    rate        NUMERIC(20,8) NOT NULL CHECK (rate > 0),
    PRIMARY KEY (pair_code, recorded_at)
);

SELECT create_hypertable(
    'sh_fx_rate_history',
    'recorded_at',
    chunk_time_interval => INTERVAL '30 days',
    if_not_exists => TRUE
);

GRANT SELECT, INSERT, UPDATE, DELETE ON sh_assets, sh_fx_rates, sh_fx_rate_history TO app_user;
