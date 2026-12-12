-- V072: Platform Market News (unified macro & crypto feed — zero overlap with 004 st_stock_news)

CREATE TABLE pl_news_item (
    id            UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    canonical_url VARCHAR(1000) NOT NULL CHECK (canonical_url LIKE 'https://%'),
    url_hash      CHAR(64)      NOT NULL UNIQUE,
    title         VARCHAR(300)  NOT NULL,
    summary       VARCHAR(1500) NOT NULL,
    source_name   VARCHAR(100)  NOT NULL,
    source_host   VARCHAR(255)  NOT NULL,
    categories    TEXT[]        NOT NULL,
    language      VARCHAR(10)   NOT NULL DEFAULT 'en',
    published_at  TIMESTAMPTZ   NOT NULL,
    fetched_at    TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_pl_news_item_published_desc
    ON pl_news_item (published_at DESC);

CREATE INDEX idx_pl_news_item_categories
    ON pl_news_item USING GIN (categories);

CREATE TABLE pl_news_asset_mention (
    news_id       UUID        NOT NULL REFERENCES pl_news_item(id) ON DELETE CASCADE,
    asset_symbol  VARCHAR(24) NOT NULL,
    market_type   VARCHAR(16) NOT NULL CHECK (market_type IN ('CRYPTO', 'US_STOCK', 'B3_STOCK', 'ETF', 'INDEX')),
    display_label VARCHAR(80) NOT NULL,
    PRIMARY KEY (news_id, asset_symbol, market_type)
);

CREATE INDEX idx_pl_news_mention_symbol
    ON pl_news_asset_mention (UPPER(asset_symbol), news_id);

GRANT SELECT, INSERT, UPDATE, DELETE ON pl_news_item, pl_news_asset_mention TO app_user;
