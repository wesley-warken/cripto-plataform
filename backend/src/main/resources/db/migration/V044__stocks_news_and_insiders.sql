-- V044: Corporate US Stock News (Finnhub /company-news + SEC EDGAR 8-K only — zero overlap with 007) and Insiders (Form 4)

CREATE TABLE st_stock_news (
    id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    canonical_url_hash CHAR(64)     NOT NULL UNIQUE,
    title              VARCHAR(320) NOT NULL,
    summary            TEXT         NULL,
    source_name        VARCHAR(80)  NOT NULL,
    external_url       TEXT         NOT NULL CHECK (external_url ~ '^https://'),
    published_at       TIMESTAMPTZ  NOT NULL,
    ingested_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_st_stock_news_published_desc ON st_stock_news (published_at DESC);

CREATE TABLE st_stock_news_ticker (
    news_id UUID        NOT NULL REFERENCES st_stock_news(id) ON DELETE CASCADE,
    ticker  VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker),
    PRIMARY KEY (news_id, ticker)
);

CREATE INDEX idx_st_stock_news_ticker_symbol ON st_stock_news_ticker (ticker, news_id);

CREATE TABLE st_insider_trade (
    id                  UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    sec_accession_key   VARCHAR(128)   NOT NULL UNIQUE,
    ticker              VARCHAR(16)    NOT NULL REFERENCES st_stock_instrument(ticker),
    insider_name        VARCHAR(160)   NOT NULL,
    executive_role      VARCHAR(120)   NOT NULL,
    transaction_type    VARCHAR(8)     NOT NULL CHECK (transaction_type IN ('BUY', 'SELL')),
    shares_quantity     NUMERIC(20, 8) NOT NULL CHECK (shares_quantity > 0),
    price_per_share_usd NUMERIC(20, 8) NULL CHECK (price_per_share_usd >= 0),
    total_value_usd     NUMERIC(28, 8) NOT NULL CHECK (total_value_usd >= 0),
    transaction_date    DATE           NOT NULL,
    filing_date         DATE           NOT NULL,
    source_name         VARCHAR(24)    NOT NULL,
    ingested_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_st_insider_ticker_date ON st_insider_trade (ticker, transaction_date DESC);
CREATE INDEX idx_st_insider_date_desc ON st_insider_trade (transaction_date DESC, total_value_usd DESC);

GRANT SELECT, INSERT, UPDATE, DELETE ON st_stock_news, st_stock_news_ticker, st_insider_trade TO app_user;
