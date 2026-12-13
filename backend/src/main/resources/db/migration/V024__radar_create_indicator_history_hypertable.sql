-- V024: Radar Crypto — Indicator Transition & Supertrend Tie-Break History Hypertable
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE rd_indicator_history (
    symbol            VARCHAR(20)   NOT NULL REFERENCES rd_asset(symbol),
    recorded_at       TIMESTAMPTZ   NOT NULL,
    cycle_id          UUID          NOT NULL,
    current_price_usd NUMERIC(20,8) NOT NULL CHECK (current_price_usd >= 0),
    trend_1h          VARCHAR(16)   NULL CHECK (trend_1h IS NULL OR trend_1h IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_short_term  VARCHAR(16)   NULL CHECK (trend_short_term IS NULL OR trend_short_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_medium_term VARCHAR(16)   NULL CHECK (trend_medium_term IS NULL OR trend_medium_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_long_term   VARCHAR(16)   NULL CHECK (trend_long_term IS NULL OR trend_long_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    supertrend_1h_dir VARCHAR(8)    NULL CHECK (supertrend_1h_dir IS NULL OR supertrend_1h_dir IN ('ALTA', 'BAIXA')),
    supertrend_4h_dir VARCHAR(8)    NULL CHECK (supertrend_4h_dir IS NULL OR supertrend_4h_dir IN ('ALTA', 'BAIXA')),
    supertrend_1d_dir VARCHAR(8)    NULL CHECK (supertrend_1d_dir IS NULL OR supertrend_1d_dir IN ('ALTA', 'BAIXA')),
    supertrend_1w_dir VARCHAR(8)    NULL CHECK (supertrend_1w_dir IS NULL OR supertrend_1w_dir IN ('ALTA', 'BAIXA')),
    macd_status       VARCHAR(12)   NULL CHECK (macd_status IS NULL OR macd_status IN ('POSITIVO', 'NEGATIVO')),
    rsi_4h            NUMERIC(8,4)  NULL,
    rsi_1d            NUMERIC(8,4)  NULL,
    PRIMARY KEY (symbol, recorded_at)
);

CREATE INDEX idx_rd_indicator_history_symbol_time_desc
    ON rd_indicator_history (symbol, recorded_at DESC);

SELECT create_hypertable(
    'rd_indicator_history',
    'recorded_at',
    chunk_time_interval => INTERVAL '7 days',
    if_not_exists => TRUE
);

DO $$
BEGIN
    ALTER TABLE rd_indicator_history SET (
        timescaledb.compress,
        timescaledb.compress_segmentby = 'symbol',
        timescaledb.compress_orderby = 'recorded_at DESC'
    );
    PERFORM add_compression_policy('rd_indicator_history', INTERVAL '14 days', if_not_exists => TRUE);
    PERFORM add_retention_policy('rd_indicator_history', INTERVAL '90 days', if_not_exists => TRUE);
EXCEPTION
    WHEN undefined_function OR feature_not_supported OR insufficient_privilege THEN
        NULL;
END
$$;

GRANT SELECT, INSERT, UPDATE, DELETE ON rd_indicator_history TO app_user;
