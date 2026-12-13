-- V040: Stocks Intelligence core catalog, quote snapshot, and isolated subview freshness telemetry

CREATE TABLE st_stock_instrument (
    ticker                      VARCHAR(16)  PRIMARY KEY CHECK (ticker ~ '^[A-Z0-9.\-]{1,12}$'),
    company_name                VARCHAR(180) NOT NULL,
    cik                         VARCHAR(10)  NULL,
    exchange                    VARCHAR(16)  NOT NULL CHECK (exchange IN ('NYSE', 'NASDAQ', 'AMEX')),
    sector_code                 VARCHAR(32)  NOT NULL,
    sector_name_pt              VARCHAR(80)  NOT NULL,
    industry_name               VARCHAR(120) NULL,
    ipo_date                    DATE         NULL,
    is_top_200                  BOOLEAN      NOT NULL DEFAULT FALSE,
    market_cap_rank             INTEGER      NULL CHECK (market_cap_rank > 0),
    is_active                   BOOLEAN      NOT NULL DEFAULT TRUE,
    last_on_demand_requested_at TIMESTAMPTZ  NULL,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE st_stock_quote_snapshot (
    ticker                  VARCHAR(16)    PRIMARY KEY REFERENCES st_stock_instrument(ticker),
    price_usd               NUMERIC(20, 8) NOT NULL CHECK (price_usd > 0),
    previous_close_usd      NUMERIC(20, 8) NOT NULL CHECK (previous_close_usd > 0),
    daily_change_pct        NUMERIC(10, 4) NOT NULL,
    price_direction         VARCHAR(8)     NOT NULL CHECK (price_direction IN ('UP', 'DOWN', 'FLAT')),
    daily_volume            NUMERIC(28, 8) NOT NULL CHECK (daily_volume >= 0),
    avg_volume_30d          NUMERIC(28, 8) NULL CHECK (avg_volume_30d >= 0),
    dollar_volume_usd       NUMERIC(28, 8) NOT NULL CHECK (dollar_volume_usd >= 0),
    market_cap_usd          NUMERIC(28, 8) NULL CHECK (market_cap_usd > 0),
    liquidity_tier          VARCHAR(16)    NOT NULL CHECK (liquidity_tier IN ('MEGA', 'LARGE', 'MID', 'SMALL')),
    low_liquidity_warning   BOOLEAN        NOT NULL DEFAULT FALSE,
    change_1h_pct           NUMERIC(10, 4) NULL,
    change_1w_pct           NUMERIC(10, 4) NULL,
    change_1m_pct           NUMERIC(10, 4) NULL,
    change_12m_pct          NUMERIC(10, 4) NULL,
    pe_ratio                NUMERIC(10, 4) NULL,
    roe_pct                 NUMERIC(10, 4) NULL,
    high_52w_usd            NUMERIC(20, 8) NULL,
    low_52w_usd             NUMERIC(20, 8) NULL,
    oscillation_1y_pct      NUMERIC(10, 4) NULL,
    distance_from_high_pct  NUMERIC(10, 4) NULL,
    rsi_14                  NUMERIC(10, 4) NULL CHECK (rsi_14 >= 0 AND rsi_14 <= 100),
    sma_20_usd              NUMERIC(20, 8) NULL,
    sma_50_usd              NUMERIC(20, 8) NULL,
    days_to_next_earnings   INTEGER        NULL CHECK (days_to_next_earnings >= 0),
    next_earnings_date      DATE           NULL,
    short_interest_pct      NUMERIC(10, 4) NULL,
    short_ratio_days        NUMERIC(10, 4) NULL,
    dividend_yield_pct      NUMERIC(10, 4) NULL,
    market_status           VARCHAR(16)    NOT NULL CHECK (market_status IN ('OPEN', 'PRE_MARKET', 'AFTER_HOURS', 'CLOSED')),
    quote_as_of             TIMESTAMPTZ    NOT NULL,
    fundamentals_as_of      TIMESTAMPTZ    NULL,
    short_interest_as_of    TIMESTAMPTZ    NULL
);

CREATE TABLE st_subview_freshness (
    subview_key          VARCHAR(32)  PRIMARY KEY,
    cadence_tier         VARCHAR(24)  NOT NULL CHECK (cadence_tier IN ('INTRADAY_15M', 'DAILY', 'QUARTERLY_13F', 'WEEKDAY_TWICE')),
    status               VARCHAR(16)  NOT NULL CHECK (status IN ('FRESH', 'STALE', 'DEGRADED')),
    last_valid_as_of_utc TIMESTAMPTZ  NULL,
    last_attempt_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    active_provider      VARCHAR(48)  NOT NULL,
    user_notice_pt_br    VARCHAR(300) NULL
);

GRANT SELECT, INSERT, UPDATE, DELETE ON st_stock_instrument, st_stock_quote_snapshot, st_subview_freshness TO app_user;
