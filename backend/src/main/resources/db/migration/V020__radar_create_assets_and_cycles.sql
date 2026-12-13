-- V020: Radar Crypto — Top 250 Monitored Assets & 5m Calculation Cycle Audit
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE rd_asset (
    symbol               VARCHAR(20)   PRIMARY KEY CHECK (symbol ~ '^[A-Z0-9]{1,20}$'),
    name                 VARCHAR(120)  NOT NULL,
    coingecko_id         VARCHAR(100)  NULL UNIQUE,
    binance_symbol       VARCHAR(24)   NULL,
    is_stablecoin        BOOLEAN       NOT NULL DEFAULT FALSE,
    market_cap_rank      INTEGER       NOT NULL CHECK (market_cap_rank >= 1),
    market_cap_usd       NUMERIC(28,8) NOT NULL CHECK (market_cap_usd >= 0),
    current_price_usd    NUMERIC(20,8) NOT NULL CHECK (current_price_usd >= 0),
    volume_24h_usd       NUMERIC(28,8) NOT NULL DEFAULT 0 CHECK (volume_24h_usd >= 0),
    price_change_pct_24h NUMERIC(12,4) NULL,
    price_decimal_places SMALLINT      NOT NULL DEFAULT 2 CHECK (price_decimal_places BETWEEN 2 AND 8),
    in_top_250           BOOLEAN       NOT NULL DEFAULT TRUE,
    quote_source         VARCHAR(20)   NOT NULL CHECK (quote_source IN ('BINANCE', 'COINGECKO')),
    quote_as_of          TIMESTAMPTZ   NOT NULL,
    updated_at           TIMESTAMPTZ   NOT NULL
);

CREATE INDEX idx_rd_asset_active_rank
    ON rd_asset (in_top_250, market_cap_rank ASC);

CREATE INDEX idx_rd_asset_name_lower
    ON rd_asset (LOWER(name));

CREATE TABLE rd_cycle_execution (
    cycle_id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    started_at          TIMESTAMPTZ  NOT NULL,
    completed_at        TIMESTAMPTZ  NULL,
    status              VARCHAR(24)  NOT NULL CHECK (status IN ('RUNNING', 'COMPLETED', 'PARTIAL_DEGRADED', 'FAILED')),
    assets_processed    INTEGER      NOT NULL DEFAULT 0 CHECK (assets_processed >= 0),
    assets_degraded     INTEGER      NOT NULL DEFAULT 0 CHECK (assets_degraded >= 0),
    binance_weight_used INTEGER      NULL CHECK (binance_weight_used IS NULL OR binance_weight_used >= 0),
    as_of               TIMESTAMPTZ  NOT NULL,
    error_summary       VARCHAR(500) NULL
);

CREATE INDEX idx_rd_cycle_execution_started_at
    ON rd_cycle_execution (started_at DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON rd_asset, rd_cycle_execution TO app_user;
