-- V022: Radar Crypto — Persistent 4-Card Macro Header & Macro History Hypertable
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE rd_macro_indicator (
    indicator_key   VARCHAR(32)   PRIMARY KEY CHECK (indicator_key IN ('BTC_DAILY_SENTIMENT', 'BTC_DOMINANCE', 'USD_TREND', 'GOLD_TREND')),
    display_label   VARCHAR(64)   NOT NULL,
    numeric_value   NUMERIC(20,8) NULL,
    unit            VARCHAR(16)   NOT NULL CHECK (unit IN ('INDEX_0_100', 'PERCENT', 'INDEX_POINTS', 'USD_OZ')),
    classification  VARCHAR(32)   NULL,
    change_pct_24h  NUMERIC(12,4) NULL,
    status          VARCHAR(16)   NOT NULL CHECK (status IN ('FRESH', 'STALE', 'UNAVAILABLE')),
    source_provider VARCHAR(32)   NULL,
    source_as_of    TIMESTAMPTZ   NULL,
    last_attempt_at TIMESTAMPTZ   NULL,
    last_error_code VARCHAR(48)   NULL
);

INSERT INTO rd_macro_indicator (indicator_key, display_label, unit, status)
VALUES
    ('BTC_DAILY_SENTIMENT', 'Sentimento Diário do Bitcoin', 'INDEX_0_100',  'UNAVAILABLE'),
    ('BTC_DOMINANCE',       'Dominância do Bitcoin (%)',    'PERCENT',      'UNAVAILABLE'),
    ('USD_TREND',           'Tendência do Dólar (USD)',     'INDEX_POINTS', 'UNAVAILABLE'),
    ('GOLD_TREND',          'Tendência do Ouro',            'USD_OZ',       'UNAVAILABLE')
ON CONFLICT (indicator_key) DO NOTHING;

CREATE TABLE rd_macro_indicator_history (
    indicator_key   VARCHAR(32)   NOT NULL REFERENCES rd_macro_indicator(indicator_key),
    observed_at     TIMESTAMPTZ   NOT NULL,
    numeric_value   NUMERIC(20,8) NOT NULL,
    classification  VARCHAR(32)   NULL,
    source_provider VARCHAR(32)   NOT NULL,
    PRIMARY KEY (indicator_key, observed_at)
);

SELECT create_hypertable(
    'rd_macro_indicator_history',
    'observed_at',
    chunk_time_interval => INTERVAL '30 days',
    if_not_exists => TRUE
);

DO $$
BEGIN
    PERFORM add_retention_policy('rd_macro_indicator_history', INTERVAL '365 days', if_not_exists => TRUE);
EXCEPTION
    WHEN undefined_function OR feature_not_supported OR insufficient_privilege THEN
        NULL;
END
$$;

GRANT SELECT, INSERT, UPDATE, DELETE ON rd_macro_indicator, rd_macro_indicator_history TO app_user;
