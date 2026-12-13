-- V023: Radar Crypto — Materialized Read Model Consolidating All 11 Technical Screening Views (Top 250)
-- ZERO DOUBLE PRECISION / REAL columns (100% NUMERIC exact precision)

CREATE TABLE rd_asset_snapshot (
    -- Block A: Identity, Liquidity, Freshness
    symbol                       VARCHAR(20)   PRIMARY KEY REFERENCES rd_asset(symbol),
    cycle_id                     UUID          NOT NULL REFERENCES rd_cycle_execution(cycle_id),
    name                         VARCHAR(120)  NOT NULL,
    is_stablecoin                BOOLEAN       NOT NULL DEFAULT FALSE,
    market_cap_rank              INTEGER       NOT NULL CHECK (market_cap_rank >= 1),
    current_price_usd            NUMERIC(20,8) NOT NULL CHECK (current_price_usd >= 0),
    market_cap_usd               NUMERIC(28,8) NOT NULL CHECK (market_cap_usd >= 0),
    volume_24h_usd               NUMERIC(28,8) NOT NULL CHECK (volume_24h_usd >= 0),
    price_decimal_places         SMALLINT      NOT NULL DEFAULT 2 CHECK (price_decimal_places BETWEEN 2 AND 8),
    data_status                  VARCHAR(16)   NOT NULL CHECK (data_status IN ('FRESH', 'STALE')),
    as_of                        TIMESTAMPTZ   NOT NULL,

    -- Block B: BTC x ALT, Intraday Changes (003/005), Performance
    btc_rel_1h                   NUMERIC(12,4) NULL,
    btc_rel_1d                   NUMERIC(12,4) NULL,
    btc_rel_7d                   NUMERIC(12,4) NULL,
    btc_rel_30d                  NUMERIC(12,4) NULL,
    btc_rel_120d                 NUMERIC(12,4) NULL,
    price_change_1h_pct          NUMERIC(12,4) NULL,
    price_change_4h_pct          NUMERIC(12,4) NULL,
    perf_1d                      NUMERIC(12,4) NULL,
    perf_1w                      NUMERIC(12,4) NULL,
    perf_1m                      NUMERIC(12,4) NULL,
    perf_3m                      NUMERIC(12,4) NULL,
    perf_6m                      NUMERIC(12,4) NULL,
    perf_1y                      NUMERIC(12,4) NULL,

    -- Block C: Trends (1h for 003 + Short/Medium/Long Term + Transitions)
    trend_1h                     VARCHAR(16)   NULL CHECK (trend_1h IS NULL OR trend_1h IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_1h_prev                VARCHAR(16)   NULL CHECK (trend_1h_prev IS NULL OR trend_1h_prev IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_1h_transition          VARCHAR(40)   NULL,
    trend_short_term             VARCHAR(16)   NULL CHECK (trend_short_term IS NULL OR trend_short_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_medium_term            VARCHAR(16)   NULL CHECK (trend_medium_term IS NULL OR trend_medium_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_long_term              VARCHAR(16)   NULL CHECK (trend_long_term IS NULL OR trend_long_term IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_short_prev             VARCHAR(16)   NULL CHECK (trend_short_prev IS NULL OR trend_short_prev IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_medium_prev            VARCHAR(16)   NULL CHECK (trend_medium_prev IS NULL OR trend_medium_prev IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_long_prev              VARCHAR(16)   NULL CHECK (trend_long_prev IS NULL OR trend_long_prev IN ('ALTA_FORTE', 'ALTA', 'NEUTRA', 'BAIXA', 'BAIXA_FORTE')),
    trend_short_transition       VARCHAR(40)   NULL,
    trend_medium_transition      VARCHAR(40)   NULL,
    trend_long_transition        VARCHAR(40)   NULL,

    -- Block D: RSI (8 numeric cols + 4 zones) & Stochastic (Fast & Slow independent)
    rsi_1h                       NUMERIC(8,4)  NULL,
    rsi_ma_1h                    NUMERIC(8,4)  NULL,
    rsi_4h                       NUMERIC(8,4)  NULL,
    rsi_ma_4h                    NUMERIC(8,4)  NULL,
    rsi_1d                       NUMERIC(8,4)  NULL,
    rsi_ma_1d                    NUMERIC(8,4)  NULL,
    rsi_1w                       NUMERIC(8,4)  NULL,
    rsi_ma_1w                    NUMERIC(8,4)  NULL,
    rsi_1h_zone                  VARCHAR(16)   NULL CHECK (rsi_1h_zone IS NULL OR rsi_1h_zone IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),
    rsi_4h_zone                  VARCHAR(16)   NULL CHECK (rsi_4h_zone IS NULL OR rsi_4h_zone IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),
    rsi_1d_zone                  VARCHAR(16)   NULL CHECK (rsi_1d_zone IS NULL OR rsi_1d_zone IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),
    rsi_1w_zone                  VARCHAR(16)   NULL CHECK (rsi_1w_zone IS NULL OR rsi_1w_zone IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),
    stoch_fast_value             NUMERIC(8,4)  NULL,
    stoch_slow_value             NUMERIC(8,4)  NULL,
    stoch_fast_status            VARCHAR(16)   NULL CHECK (stoch_fast_status IS NULL OR stoch_fast_status IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),
    stoch_slow_status            VARCHAR(16)   NULL CHECK (stoch_slow_status IS NULL OR stoch_slow_status IN ('SOBREVENDIDO', 'NEUTRO', 'SOBRECOMPRADO')),

    -- Block E: Supertrend, Attention Volume, MACD, Bollinger
    supertrend_1h_dir            VARCHAR(8)    NULL CHECK (supertrend_1h_dir IS NULL OR supertrend_1h_dir IN ('ALTA', 'BAIXA')),
    supertrend_4h_dir            VARCHAR(8)    NULL CHECK (supertrend_4h_dir IS NULL OR supertrend_4h_dir IN ('ALTA', 'BAIXA')),
    supertrend_1d_dir            VARCHAR(8)    NULL CHECK (supertrend_1d_dir IS NULL OR supertrend_1d_dir IN ('ALTA', 'BAIXA')),
    supertrend_1w_dir            VARCHAR(8)    NULL CHECK (supertrend_1w_dir IS NULL OR supertrend_1w_dir IN ('ALTA', 'BAIXA')),
    supertrend_1h_flip_price     NUMERIC(20,8) NULL,
    supertrend_4h_flip_price     NUMERIC(20,8) NULL,
    supertrend_1d_flip_price     NUMERIC(20,8) NULL,
    supertrend_1w_flip_price     NUMERIC(20,8) NULL,
    daily_signed_change_pct      NUMERIC(12,4) NULL,
    daily_abs_change_pct         NUMERIC(12,4) NULL,
    avg_10d_abs_change_pct       NUMERIC(12,4) NULL,
    attention_volume_ratio       NUMERIC(12,4) NULL,
    attention_volume_triggered   BOOLEAN       NOT NULL DEFAULT FALSE,
    attention_volume_direction   VARCHAR(12)   NULL CHECK (attention_volume_direction IS NULL OR attention_volume_direction IN ('POSITIVO', 'NEGATIVO')),
    macd_line                    NUMERIC(20,8) NULL,
    macd_signal_line             NUMERIC(20,8) NULL,
    macd_histogram               NUMERIC(20,8) NULL,
    macd_status                  VARCHAR(12)   NULL CHECK (macd_status IS NULL OR macd_status IN ('POSITIVO', 'NEGATIVO')),
    bb_upper_price               NUMERIC(20,8) NULL,
    bb_middle_price              NUMERIC(20,8) NULL,
    bb_lower_price               NUMERIC(20,8) NULL,
    bb_upper_position            VARCHAR(8)    NULL CHECK (bb_upper_position IS NULL OR bb_upper_position IN ('ACIMA', 'ABAIXO')),
    bb_lower_position            VARCHAR(8)    NULL CHECK (bb_lower_position IS NULL OR bb_lower_position IN ('ACIMA', 'ABAIXO')),

    -- Block F: SMA/EMA Alignment & Classic Daily Pivot Points
    sma_9_vs_12                  VARCHAR(8)    NULL CHECK (sma_9_vs_12 IS NULL OR sma_9_vs_12 IN ('ACIMA', 'ABAIXO')),
    sma_9_vs_26                  VARCHAR(8)    NULL CHECK (sma_9_vs_26 IS NULL OR sma_9_vs_26 IN ('ACIMA', 'ABAIXO')),
    sma_9_vs_50                  VARCHAR(8)    NULL CHECK (sma_9_vs_50 IS NULL OR sma_9_vs_50 IN ('ACIMA', 'ABAIXO')),
    sma_9_vs_100                 VARCHAR(8)    NULL CHECK (sma_9_vs_100 IS NULL OR sma_9_vs_100 IN ('ACIMA', 'ABAIXO')),
    ema_9_vs_12                  VARCHAR(8)    NULL CHECK (ema_9_vs_12 IS NULL OR ema_9_vs_12 IN ('ACIMA', 'ABAIXO')),
    ema_9_vs_26                  VARCHAR(8)    NULL CHECK (ema_9_vs_26 IS NULL OR ema_9_vs_26 IN ('ACIMA', 'ABAIXO')),
    ema_9_vs_50                  VARCHAR(8)    NULL CHECK (ema_9_vs_50 IS NULL OR ema_9_vs_50 IN ('ACIMA', 'ABAIXO')),
    ema_9_vs_100                 VARCHAR(8)    NULL CHECK (ema_9_vs_100 IS NULL OR ema_9_vs_100 IN ('ACIMA', 'ABAIXO')),
    ema_12_vs_50_1h              VARCHAR(8)    NULL CHECK (ema_12_vs_50_1h IS NULL OR ema_12_vs_50_1h IN ('ACIMA', 'ABAIXO')),
    ema_12_vs_50_4h              VARCHAR(8)    NULL CHECK (ema_12_vs_50_4h IS NULL OR ema_12_vs_50_4h IN ('ACIMA', 'ABAIXO')),
    ema_12_vs_50_1d              VARCHAR(8)    NULL CHECK (ema_12_vs_50_1d IS NULL OR ema_12_vs_50_1d IN ('ACIMA', 'ABAIXO')),
    pivot_point                  NUMERIC(20,8) NULL,
    support_1                    NUMERIC(20,8) NULL,
    support_2                    NUMERIC(20,8) NULL,
    support_3                    NUMERIC(20,8) NULL,
    resistance_1                 NUMERIC(20,8) NULL,
    resistance_2                 NUMERIC(20,8) NULL,
    resistance_3                 NUMERIC(20,8) NULL,

    CONSTRAINT chk_rd_snap_pivot_order CHECK (
        (pivot_point IS NULL AND support_1 IS NULL AND support_2 IS NULL AND support_3 IS NULL
            AND resistance_1 IS NULL AND resistance_2 IS NULL AND resistance_3 IS NULL)
        OR (
            pivot_point IS NOT NULL AND support_1 IS NOT NULL AND support_2 IS NOT NULL AND support_3 IS NOT NULL
            AND resistance_1 IS NOT NULL AND resistance_2 IS NOT NULL AND resistance_3 IS NOT NULL
            AND support_3 <= support_2
            AND support_2 <= support_1
            AND support_1 <= pivot_point
            AND pivot_point <= resistance_1
            AND resistance_1 <= resistance_2
            AND resistance_2 <= resistance_3
        )
    )
);

CREATE INDEX idx_rd_snap_rank
    ON rd_asset_snapshot (market_cap_rank ASC);

CREATE INDEX idx_rd_snap_trend_short
    ON rd_asset_snapshot (trend_short_term, market_cap_rank ASC);

CREATE INDEX idx_rd_snap_rsi_4h_1d
    ON rd_asset_snapshot (rsi_4h, rsi_1d, market_cap_rank ASC);

CREATE INDEX idx_rd_snap_attention
    ON rd_asset_snapshot (attention_volume_triggered, attention_volume_ratio DESC NULLS LAST);

CREATE INDEX idx_rd_snap_macd
    ON rd_asset_snapshot (macd_status, market_cap_rank ASC);

CREATE INDEX idx_rd_snap_supertrend
    ON rd_asset_snapshot (supertrend_1d_dir, supertrend_4h_dir, market_cap_rank ASC);

GRANT SELECT, INSERT, UPDATE, DELETE ON rd_asset_snapshot TO app_user;
