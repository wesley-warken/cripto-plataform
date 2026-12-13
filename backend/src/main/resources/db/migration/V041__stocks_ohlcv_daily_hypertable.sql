-- V041: 5Y Daily OHLCV TimescaleDB Hypertable (zero external FK pointing to hypertable)

CREATE TABLE st_stock_ohlcv_daily (
    ticker         VARCHAR(16)    NOT NULL REFERENCES st_stock_instrument(ticker),
    bucket_time    TIMESTAMPTZ    NOT NULL,
    trade_date     DATE           NOT NULL,
    open_price     NUMERIC(20, 8) NOT NULL CHECK (open_price > 0),
    high_price     NUMERIC(20, 8) NOT NULL CHECK (high_price >= open_price AND high_price >= close_price),
    low_price      NUMERIC(20, 8) NOT NULL CHECK (low_price > 0 AND low_price <= open_price AND low_price <= close_price),
    close_price    NUMERIC(20, 8) NOT NULL CHECK (close_price > 0),
    adjusted_close NUMERIC(20, 8) NOT NULL CHECK (adjusted_close > 0),
    volume         NUMERIC(28, 8) NOT NULL CHECK (volume >= 0),
    PRIMARY KEY (ticker, bucket_time)
);

SELECT create_hypertable(
    'st_stock_ohlcv_daily',
    'bucket_time',
    chunk_time_interval => INTERVAL '90 days',
    if_not_exists => TRUE
);

ALTER TABLE st_stock_ohlcv_daily SET (
    timescaledb.compress,
    timescaledb.compress_segmentby = 'ticker',
    timescaledb.compress_orderby = 'bucket_time DESC'
);

SELECT add_compression_policy('st_stock_ohlcv_daily', INTERVAL '180 days', if_not_exists => TRUE);
SELECT add_retention_policy('st_stock_ohlcv_daily', INTERVAL '6 years', if_not_exists => TRUE);

CREATE INDEX idx_st_ohlcv_ticker_trade_date_desc
    ON st_stock_ohlcv_daily (ticker, trade_date DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON st_stock_ohlcv_daily TO app_user;
