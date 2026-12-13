-- V021: Radar Crypto — OHLCV Time-Series Hypertable (TimescaleDB)
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE rd_ohlcv_candle (
    symbol           VARCHAR(20)   NOT NULL REFERENCES rd_asset(symbol),
    timeframe        VARCHAR(4)    NOT NULL CHECK (timeframe IN ('30m', '1h', '4h', '1d', '1w')),
    open_time        TIMESTAMPTZ   NOT NULL,
    close_time       TIMESTAMPTZ   NOT NULL,
    open_price       NUMERIC(20,8) NOT NULL CHECK (open_price >= 0),
    high_price       NUMERIC(20,8) NOT NULL CHECK (high_price >= open_price AND high_price >= close_price AND high_price >= low_price),
    low_price        NUMERIC(20,8) NOT NULL CHECK (low_price >= 0 AND low_price <= open_price AND low_price <= close_price),
    close_price      NUMERIC(20,8) NOT NULL CHECK (close_price >= 0),
    volume_base      NUMERIC(28,8) NOT NULL DEFAULT 0 CHECK (volume_base >= 0),
    volume_quote_usd NUMERIC(28,8) NOT NULL DEFAULT 0 CHECK (volume_quote_usd >= 0),
    is_closed        BOOLEAN       NOT NULL DEFAULT TRUE,
    source           VARCHAR(20)   NOT NULL CHECK (source IN ('BINANCE', 'COINGECKO', 'SYNTHETIC_STABLE')),
    ingested_at      TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (symbol, timeframe, open_time)
);

CREATE INDEX idx_rd_ohlcv_symbol_tf_time_desc
    ON rd_ohlcv_candle (symbol, timeframe, open_time DESC);

SELECT create_hypertable(
    'rd_ohlcv_candle',
    'open_time',
    chunk_time_interval => INTERVAL '14 days',
    if_not_exists => TRUE
);

DO $$
BEGIN
    ALTER TABLE rd_ohlcv_candle SET (
        timescaledb.compress,
        timescaledb.compress_segmentby = 'symbol, timeframe',
        timescaledb.compress_orderby = 'open_time DESC'
    );
    PERFORM add_compression_policy('rd_ohlcv_candle', INTERVAL '30 days', if_not_exists => TRUE);
    PERFORM add_retention_policy('rd_ohlcv_candle', INTERVAL '1825 days', if_not_exists => TRUE);
EXCEPTION
    WHEN undefined_function OR feature_not_supported OR insufficient_privilege THEN
        NULL;
END
$$;

GRANT SELECT, INSERT, UPDATE, DELETE ON rd_ohlcv_candle TO app_user;
