-- V045: Institutional Funds (SEC Form 13F), US ETFs & Constituents, and US Dividends

CREATE TABLE st_institutional_fund (
    id                      UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    cik                     VARCHAR(10)    NOT NULL UNIQUE,
    fund_name               VARCHAR(180)   NOT NULL,
    manager_name            VARCHAR(160)   NULL,
    report_quarter          VARCHAR(10)    NOT NULL,
    quarter_end_date        DATE           NOT NULL,
    filing_date             DATE           NOT NULL,
    quarterly_return_pct    NUMERIC(10, 4) NULL,
    total_equity_value_usd  NUMERIC(28, 8) NOT NULL CHECK (total_equity_value_usd >= 0),
    total_positions_count   INTEGER        NOT NULL CHECK (total_positions_count >= 0),
    new_entries_count       INTEGER        NOT NULL CHECK (new_entries_count >= 0),
    increased_count         INTEGER        NOT NULL CHECK (increased_count >= 0),
    reduced_or_exited_count INTEGER        NOT NULL CHECK (reduced_or_exited_count >= 0),
    lag_disclosure_notice   TEXT           NOT NULL,
    updated_at              TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE st_fund_holding (
    id                     UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    fund_id                UUID           NOT NULL REFERENCES st_institutional_fund(id) ON DELETE CASCADE,
    report_quarter         VARCHAR(10)    NOT NULL,
    ticker                 VARCHAR(16)    NULL,
    cusip                  VARCHAR(9)     NOT NULL,
    issuer_name            VARCHAR(180)   NOT NULL,
    portfolio_weight_pct   NUMERIC(10, 4) NOT NULL CHECK (portfolio_weight_pct >= 0 AND portfolio_weight_pct <= 100),
    position_value_usd     NUMERIC(28, 8) NOT NULL CHECK (position_value_usd >= 0),
    shares_held            NUMERIC(20, 8) NOT NULL CHECK (shares_held >= 0),
    change_type            VARCHAR(16)    NOT NULL CHECK (change_type IN ('NEW', 'INCREASED', 'REDUCED', 'UNCHANGED', 'EXITED')),
    shares_change_pct      NUMERIC(10, 4) NULL,
    period_performance_pct NUMERIC(10, 4) NULL,
    UNIQUE (fund_id, report_quarter, cusip)
);

CREATE INDEX idx_st_fund_holding_fund_weight ON st_fund_holding (fund_id, portfolio_weight_pct DESC);

CREATE TABLE st_etf (
    ticker             VARCHAR(16)    PRIMARY KEY,
    name               VARCHAR(180)   NOT NULL,
    category           VARCHAR(24)    NOT NULL CHECK (category IN ('BROAD_INDEX', 'THEMATIC', 'SECTOR')),
    theme_label_pt     VARCHAR(80)    NOT NULL,
    price_usd          NUMERIC(20, 8) NOT NULL CHECK (price_usd > 0),
    daily_change_pct   NUMERIC(10, 4) NOT NULL,
    aum_usd            NUMERIC(28, 8) NULL,
    expense_ratio_pct  NUMERIC(10, 4) NULL,
    dividend_yield_pct NUMERIC(10, 4) NULL,
    constituents_count INTEGER        NOT NULL DEFAULT 0,
    quote_as_of        TIMESTAMPTZ    NOT NULL,
    constituents_as_of TIMESTAMPTZ    NULL
);

CREATE TABLE st_etf_constituent (
    id                 UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    etf_ticker         VARCHAR(16)    NOT NULL REFERENCES st_etf(ticker) ON DELETE CASCADE,
    constituent_ticker VARCHAR(16)    NOT NULL,
    constituent_name   VARCHAR(180)   NOT NULL,
    weight_pct         NUMERIC(10, 4) NOT NULL CHECK (weight_pct >= 0 AND weight_pct <= 100),
    shares_held        NUMERIC(20, 8) NULL,
    as_of_date         DATE           NOT NULL,
    UNIQUE (etf_ticker, constituent_ticker)
);

CREATE INDEX idx_st_etf_constituent_weight ON st_etf_constituent (etf_ticker, weight_pct DESC);

CREATE TABLE st_dividend (
    id                   UUID           PRIMARY KEY DEFAULT gen_random_uuid(),
    ticker               VARCHAR(16)    NOT NULL REFERENCES st_stock_instrument(ticker),
    ex_dividend_date     DATE           NOT NULL,
    record_date          DATE           NULL,
    payment_date         DATE           NULL,
    declaration_date     DATE           NULL,
    amount_per_share_usd NUMERIC(20, 8) NOT NULL CHECK (amount_per_share_usd > 0),
    annualized_yield_pct NUMERIC(10, 4) NULL CHECK (annualized_yield_pct >= 0),
    frequency            VARCHAR(16)    NOT NULL CHECK (frequency IN ('MONTHLY', 'QUARTERLY', 'SEMI_ANNUAL', 'ANNUAL', 'SPECIAL')),
    updated_at           TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    UNIQUE (ticker, ex_dividend_date, frequency)
);

CREATE INDEX idx_st_dividend_yield_desc ON st_dividend (annualized_yield_pct DESC NULLS LAST, ex_dividend_date DESC);
CREATE INDEX idx_st_dividend_ex_date ON st_dividend (ex_dividend_date ASC);

GRANT SELECT, INSERT, UPDATE, DELETE ON st_institutional_fund, st_fund_holding, st_etf, st_etf_constituent, st_dividend TO app_user;
