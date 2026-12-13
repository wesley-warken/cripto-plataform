-- V042: Macro indices, sector heatmap performance, and Single Source of Truth NYSE/Nasdaq holiday calendar (2026-2027)

CREATE TABLE st_macro_index (
    index_code       VARCHAR(16)    PRIMARY KEY CHECK (index_code IN ('IBOVESPA', 'SP500', 'NASDAQ', 'USDBRL')),
    display_name     VARCHAR(64)    NOT NULL,
    current_value    NUMERIC(20, 8) NOT NULL,
    daily_change_pct NUMERIC(10, 4) NOT NULL,
    unit_currency    VARCHAR(8)     NOT NULL CHECK (unit_currency IN ('PTS', 'USD', 'BRL')),
    market_status    VARCHAR(16)    NOT NULL CHECK (market_status IN ('OPEN', 'PRE_MARKET', 'AFTER_HOURS', 'CLOSED')),
    reference_as_of  TIMESTAMPTZ    NOT NULL,
    source_name      VARCHAR(32)    NOT NULL
);

CREATE TABLE st_sector_performance (
    sector_code           VARCHAR(32)    NOT NULL,
    period_type           VARCHAR(8)     NOT NULL CHECK (period_type IN ('DAY', 'WEEK', 'MONTH', 'YEAR')),
    sector_name_pt        VARCHAR(80)    NOT NULL,
    return_pct            NUMERIC(10, 4) NOT NULL,
    monitored_stock_count INTEGER        NOT NULL CHECK (monitored_stock_count >= 0),
    small_sample_warning  BOOLEAN        NOT NULL,
    leader_ticker         VARCHAR(16)    NULL,
    laggard_ticker        VARCHAR(16)    NULL,
    calculated_as_of      TIMESTAMPTZ    NOT NULL,
    PRIMARY KEY (sector_code, period_type)
);

CREATE TABLE st_us_market_holiday (
    holiday_date DATE        PRIMARY KEY,
    holiday_name VARCHAR(80) NOT NULL,
    closure_type VARCHAR(16) NOT NULL CHECK (closure_type IN ('FULL_CLOSE', 'EARLY_CLOSE_1300'))
);

-- Official NYSE / Nasdaq holidays and 13:00 ET early closes for 2026 and 2027 (Single Source of Truth for 004/005/006)
INSERT INTO st_us_market_holiday (holiday_date, holiday_name, closure_type) VALUES
    -- 2026 NYSE / Nasdaq Calendar
    ('2026-01-01', 'New Year''s Day', 'FULL_CLOSE'),
    ('2026-01-19', 'Martin Luther King, Jr. Day', 'FULL_CLOSE'),
    ('2026-02-16', 'Washington''s Birthday', 'FULL_CLOSE'),
    ('2026-04-03', 'Good Friday', 'FULL_CLOSE'),
    ('2026-05-25', 'Memorial Day', 'FULL_CLOSE'),
    ('2026-06-19', 'Juneteenth National Independence Day', 'FULL_CLOSE'),
    ('2026-07-03', 'Independence Day (Observed)', 'FULL_CLOSE'),
    ('2026-09-07', 'Labor Day', 'FULL_CLOSE'),
    ('2026-11-26', 'Thanksgiving Day', 'FULL_CLOSE'),
    ('2026-11-27', 'Day After Thanksgiving (Early Close 13:00 ET)', 'EARLY_CLOSE_1300'),
    ('2026-12-24', 'Christmas Eve (Early Close 13:00 ET)', 'EARLY_CLOSE_1300'),
    ('2026-12-25', 'Christmas Day', 'FULL_CLOSE'),
    -- 2027 NYSE / Nasdaq Calendar
    ('2027-01-01', 'New Year''s Day', 'FULL_CLOSE'),
    ('2027-01-18', 'Martin Luther King, Jr. Day', 'FULL_CLOSE'),
    ('2027-02-15', 'Washington''s Birthday', 'FULL_CLOSE'),
    ('2027-03-26', 'Good Friday', 'FULL_CLOSE'),
    ('2027-05-31', 'Memorial Day', 'FULL_CLOSE'),
    ('2027-06-18', 'Juneteenth National Independence Day (Observed)', 'FULL_CLOSE'),
    ('2027-07-02', 'Day Before Independence Day (Early Close 13:00 ET)', 'EARLY_CLOSE_1300'),
    ('2027-07-05', 'Independence Day (Observed)', 'FULL_CLOSE'),
    ('2027-09-06', 'Labor Day', 'FULL_CLOSE'),
    ('2027-11-25', 'Thanksgiving Day', 'FULL_CLOSE'),
    ('2027-11-26', 'Day After Thanksgiving (Early Close 13:00 ET)', 'EARLY_CLOSE_1300'),
    ('2027-12-24', 'Christmas Day (Observed)', 'FULL_CLOSE')
ON CONFLICT (holiday_date) DO NOTHING;

GRANT SELECT, INSERT, UPDATE, DELETE ON st_macro_index, st_sector_performance, st_us_market_holiday TO app_user;
