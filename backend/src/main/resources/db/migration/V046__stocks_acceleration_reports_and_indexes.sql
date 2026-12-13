-- V046: Acceleration cards, daily reports, composite NULLS LAST indexes, search indexes, and initial seeds
-- Reserved free slots for future evolution: V047, V048, V049 (post-range policy: V049_1__...)

CREATE TABLE st_acceleration_card (
    id                      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    ticker                  VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker),
    calculation_date        DATE        NOT NULL,
    score                   SMALLINT    NOT NULL CHECK (score BETWEEN 0 AND 100),
    stage                   VARCHAR(24) NOT NULL CHECK (stage IN ('EARLY_GREEN', 'HEATED_YELLOW', 'BREAKOUT_ADVANCED')),
    stage_color             VARCHAR(16) NOT NULL CHECK (stage_color IN ('GREEN', 'YELLOW', 'CYAN')),
    component_scores_json   JSONB       NOT NULL,
    explanation_pt_br       TEXT        NOT NULL,
    generation_source       VARCHAR(24) NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK')),
    key_metrics_json        JSONB       NOT NULL,
    linked_news_ids         JSONB       NOT NULL DEFAULT '[]'::jsonb,
    non_advisory_disclaimer TEXT        NOT NULL,
    generated_at            TIMESTAMPTZ NOT NULL,
    UNIQUE (ticker, calculation_date)
);

CREATE INDEX idx_st_acceleration_date_score ON st_acceleration_card (calculation_date DESC, score DESC);

CREATE TABLE st_daily_report (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    trading_date            DATE         NOT NULL,
    edition_type            VARCHAR(16)  NOT NULL CHECK (edition_type IN ('PRE_MARKET', 'MARKET_CLOSE')),
    generated_at_utc        TIMESTAMPTZ  NOT NULL,
    title_pt_br             VARCHAR(220) NOT NULL,
    executive_summary_pt_br TEXT         NOT NULL,
    market_indicators_json  JSONB        NOT NULL,
    stock_highlights_json   JSONB        NOT NULL,
    generation_source       VARCHAR(24)  NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK')),
    non_advisory_disclaimer TEXT         NOT NULL,
    UNIQUE (trading_date, edition_type)
);

CREATE INDEX idx_st_daily_report_date_desc ON st_daily_report (trading_date DESC, generated_at_utc DESC);

-- Composite NULLS LAST indexes for Market screener sorting & filtering (FR-011)
CREATE INDEX idx_st_quote_market_cap_desc ON st_stock_quote_snapshot (market_cap_usd DESC NULLS LAST);
CREATE INDEX idx_st_quote_pe_asc ON st_stock_quote_snapshot (pe_ratio ASC NULLS LAST);
CREATE INDEX idx_st_quote_pe_desc ON st_stock_quote_snapshot (pe_ratio DESC NULLS LAST);
CREATE INDEX idx_st_quote_roe_desc ON st_stock_quote_snapshot (roe_pct DESC NULLS LAST);
CREATE INDEX idx_st_quote_rsi_asc ON st_stock_quote_snapshot (rsi_14 ASC NULLS LAST);
CREATE INDEX idx_st_quote_distance_high_desc ON st_stock_quote_snapshot (distance_from_high_pct DESC NULLS LAST);
CREATE INDEX idx_st_quote_days_earnings_asc ON st_stock_quote_snapshot (days_to_next_earnings ASC NULLS LAST);
CREATE INDEX idx_st_quote_daily_change_desc ON st_stock_quote_snapshot (daily_change_pct DESC);
CREATE INDEX idx_st_quote_dollar_volume_desc ON st_stock_quote_snapshot (dollar_volume_usd DESC);
CREATE INDEX idx_st_quote_short_interest_desc ON st_stock_quote_snapshot (short_interest_pct DESC NULLS LAST);

-- Search indexes on st_stock_instrument
CREATE INDEX idx_st_instrument_top200_rank ON st_stock_instrument (is_top_200, market_cap_rank ASC NULLS LAST);
CREATE INDEX idx_st_instrument_sector ON st_stock_instrument (sector_code, is_active);
CREATE INDEX idx_st_instrument_company_lower ON st_stock_instrument (LOWER(company_name));

-- Initial seed of all 15 isolated subview freshness records (13 subviews + SHORT_INTEREST & IPOS)
INSERT INTO st_subview_freshness (subview_key, cadence_tier, status, last_valid_as_of_utc, last_attempt_at, active_provider, user_notice_pt_br) VALUES
    ('OVERVIEW',          'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'YAHOO_BATCH',   NULL),
    ('MARKET',            'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'YAHOO_BATCH',   NULL),
    ('TICKER_DETAIL',     'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'YAHOO_BATCH',   NULL),
    ('EARNINGS',          'DAILY',         'FRESH', NOW(), NOW(), 'FINNHUB',       NULL),
    ('NEWS',              'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'FINNHUB_COMPANY_NEWS', NULL),
    ('INSIDERS',          'DAILY',         'FRESH', NOW(), NOW(), 'SEC_EDGAR',     NULL),
    ('FUNDS',             'QUARTERLY_13F', 'FRESH', NOW(), NOW(), 'SEC_EDGAR',     NULL),
    ('ETFS',              'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'YAHOO_BATCH',   NULL),
    ('DIVIDENDS',         'DAILY',         'FRESH', NOW(), NOW(), 'NASDAQ_PUBLIC', NULL),
    ('COMPARE',           'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'LOCAL_OHLCV',   NULL),
    ('ECONOMIC_CALENDAR', 'DAILY',         'FRESH', NOW(), NOW(), 'NASDAQ_PUBLIC', NULL),
    ('ACCELERATION',      'INTRADAY_15M',  'FRESH', NOW(), NOW(), 'LOCAL_ENGINE',  NULL),
    ('REPORTS',           'WEEKDAY_TWICE', 'FRESH', NOW(), NOW(), 'LOCAL_ENGINE',  NULL),
    ('SHORT_INTEREST',    'DAILY',         'FRESH', NOW(), NOW(), 'FINNHUB',       NULL),
    ('IPOS',              'DAILY',         'FRESH', NOW(), NOW(), 'NASDAQ_PUBLIC', NULL)
ON CONFLICT (subview_key) DO NOTHING;

-- Base GICS sector performance baseline (zero monitored stocks until first sync populates actual counts)
INSERT INTO st_sector_performance (sector_code, period_type, sector_name_pt, return_pct, monitored_stock_count, small_sample_warning, leader_ticker, laggard_ticker, calculated_as_of) VALUES
    ('INFORMATION_TECHNOLOGY', 'DAY', 'Tecnologia da Informação', 0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('HEALTH_CARE',            'DAY', 'Saúde',                    0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('FINANCIALS',             'DAY', 'Financeiro',               0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('CONSUMER_DISCRETIONARY', 'DAY', 'Consumo Discricionário',   0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('COMMUNICATION_SERVICES', 'DAY', 'Serviços de Comunicação',  0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('INDUSTRIALS',            'DAY', 'Indústria',                0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('CONSUMER_STAPLES',       'DAY', 'Consumo Básico',           0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('ENERGY',                 'DAY', 'Energia',                  0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('UTILITIES',              'DAY', 'Utilidade Pública',        0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('REAL_ESTATE',            'DAY', 'Imobiliário',              0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('MATERIALS',              'DAY', 'Materiais Básicos',        0.0000, 0, TRUE, NULL, NULL, NOW()),
    ('LIFE_SCIENCES',          'DAY', 'Ciências da Vida',         0.0000, 0, TRUE, NULL, NULL, NOW())
ON CONFLICT (sector_code, period_type) DO NOTHING;

-- Base catalog of US broad-index, thematic & sector ETFs (placeholder quotes updated by 15m sync)
INSERT INTO st_etf (ticker, name, category, theme_label_pt, price_usd, daily_change_pct, aum_usd, expense_ratio_pct, dividend_yield_pct, constituents_count, quote_as_of, constituents_as_of) VALUES
    ('SPY',  'SPDR S&P 500 ETF Trust',                'BROAD_INDEX', 'Índice Amplo EUA (S&P 500)', 590.00000000, 0.0000, 620000000000.00000000, 0.0945, 1.2100, 503, NOW(), NOW()),
    ('VOO',  'Vanguard S&P 500 ETF',                  'BROAD_INDEX', 'Índice Amplo EUA (S&P 500)', 542.00000000, 0.0000, 580000000000.00000000, 0.0300, 1.2400, 503, NOW(), NOW()),
    ('QQQ',  'Invesco QQQ Trust',                     'BROAD_INDEX', 'Nasdaq-100',                 510.00000000, 0.0000, 315000000000.00000000, 0.2000, 0.5800, 101, NOW(), NOW()),
    ('IWM',  'iShares Russell 2000 ETF',              'BROAD_INDEX', 'Small Caps EUA',             225.00000000, 0.0000,  72000000000.00000000, 0.1900, 1.1500, 1960, NOW(), NOW()),
    ('DIA',  'SPDR Dow Jones Industrial Average ETF', 'BROAD_INDEX', 'Dow Jones 30',               435.00000000, 0.0000,  37000000000.00000000, 0.1600, 1.6200, 30, NOW(), NOW()),
    ('SMH',  'VanEck Semiconductor ETF',              'THEMATIC',    'Semicondutores',             250.00000000, 0.0000,  24000000000.00000000, 0.3500, 0.4500, 26, NOW(), NOW()),
    ('BOTZ', 'Global X Robotics & AI ETF',            'THEMATIC',    'Inteligência Artificial',     33.00000000, 0.0000,   2800000000.00000000, 0.6800, 0.2100, 45, NOW(), NOW()),
    ('XLK',  'Technology Select Sector SPDR Fund',    'SECTOR',      'Tecnologia da Informação',   232.00000000, 0.0000,  71000000000.00000000, 0.0900, 0.6500, 69, NOW(), NOW()),
    ('XLV',  'Health Care Select Sector SPDR Fund',   'SECTOR',      'Saúde',                      148.00000000, 0.0000,  41000000000.00000000, 0.0900, 1.5200, 62, NOW(), NOW()),
    ('XLF',  'Financial Select Sector SPDR Fund',     'SECTOR',      'Financeiro',                  49.00000000, 0.0000,  50000000000.00000000, 0.0900, 1.3800, 73, NOW(), NOW()),
    ('XLE',  'Energy Select Sector SPDR Fund',        'SECTOR',      'Energia',                     91.00000000, 0.0000,  36000000000.00000000, 0.0900, 3.2500, 23, NOW(), NOW()),
    ('SCHD', 'Schwab U.S. Dividend Equity ETF',       'THEMATIC',    'Dividendos EUA',              28.50000000, 0.0000,  66000000000.00000000, 0.0600, 3.5500, 100, NOW(), NOW())
ON CONFLICT (ticker) DO NOTHING;

GRANT SELECT, INSERT, UPDATE, DELETE ON st_acceleration_card, st_daily_report TO app_user;
