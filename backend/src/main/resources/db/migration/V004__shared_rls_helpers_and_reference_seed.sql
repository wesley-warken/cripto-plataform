-- V004: Shared RLS helper functions (app.current_owner_id) and idempotent reference seed
-- Single Sources of Truth policy: ZERO sh_market_quotes or sh_ohlcv_candles tables in shared.

CREATE OR REPLACE FUNCTION sh_current_owner_id()
RETURNS UUID
LANGUAGE sql
STABLE
AS $$
    SELECT NULLIF(current_setting('app.current_owner_id', true), '')::UUID;
$$;

CREATE OR REPLACE FUNCTION sh_set_current_owner_id(p_owner_id UUID)
RETURNS VOID
LANGUAGE sql
VOLATILE
AS $$
    SELECT set_config('app.current_owner_id', p_owner_id::text, true);
$$;

GRANT EXECUTE ON FUNCTION sh_current_owner_id() TO app_user;
GRANT EXECUTE ON FUNCTION sh_set_current_owner_id(UUID) TO app_user;

-- Idempotent canonical reference assets seed
INSERT INTO sh_assets (symbol, market_type, display_name, primary_quote_currency, available_quote_currencies, is_stablecoin, market_cap_rank, coingecko_id, binance_symbol, cik)
VALUES
    ('BTC',    'CRYPTO',   'Bitcoin',        'USD', ARRAY['USD', 'BRL', 'EUR'], FALSE, 1,   'bitcoin',      'BTCUSDT',   NULL),
    ('ETH',    'CRYPTO',   'Ethereum',       'USD', ARRAY['USD', 'BRL', 'EUR'], FALSE, 2,   'ethereum',     'ETHUSDT',   NULL),
    ('USDT',   'CRYPTO',   'Tether',         'USD', ARRAY['USD', 'BRL', 'EUR'], TRUE,  3,   'tether',       'USDTBRL',   NULL),
    ('SOL',    'CRYPTO',   'Solana',         'USD', ARRAY['USD', 'BRL'],        FALSE, 4,   'solana',       'SOLUSDT',   NULL),
    ('USDC',   'CRYPTO',   'USD Coin',       'USD', ARRAY['USD', 'BRL', 'EUR'], TRUE,  6,   'usd-coin',     'USDCUSDT',  NULL),
    ('DOGE',   'CRYPTO',   'Dogecoin',       'USD', ARRAY['USD'],               FALSE, 8,   'dogecoin',     'DOGEUSDT',  NULL),
    ('TON',    'CRYPTO',   'Toncoin',        'USD', ARRAY['USD'],               FALSE, 12,  'the-open-network', 'TONUSDT', NULL),
    ('SUI',    'CRYPTO',   'Sui',            'USD', ARRAY['USD'],               FALSE, 15,  'sui',          'SUIUSDT',   NULL),
    ('PEPE',   'CRYPTO',   'Pepe',           'USD', ARRAY['USD'],               FALSE, 25,  'pepe',         'PEPEUSDT',  NULL),
    ('POPCAT', 'CRYPTO',   'Popcat',         'USD', ARRAY['USD'],               FALSE, 80,  'popcat',       'POPCATUSDT',NULL),
    ('NVDA',   'US_STOCK', 'NVIDIA Corp.',   'USD', ARRAY['USD'],               FALSE, 1,   NULL,           NULL,        '0001045810'),
    ('AAPL',   'US_STOCK', 'Apple Inc.',     'USD', ARRAY['USD'],               FALSE, 2,   NULL,           NULL,        '0000320193'),
    ('MSFT',   'US_STOCK', 'Microsoft Corp.','USD', ARRAY['USD'],               FALSE, 3,   NULL,           NULL,        '0000789019'),
    ('SPY',    'ETF',      'SPDR S&P 500',   'USD', ARRAY['USD'],               FALSE, NULL,NULL,           NULL,        NULL),
    ('PETR4',  'B3_STOCK', 'Petrobras PN',   'BRL', ARRAY['BRL'],               FALSE, NULL,NULL,           NULL,        NULL),
    ('VALE3',  'B3_STOCK', 'Vale ON',        'BRL', ARRAY['BRL'],               FALSE, NULL,NULL,           NULL,        NULL),
    ('ITUB4',  'B3_STOCK', 'Itau Unibanco',  'BRL', ARRAY['BRL'],               FALSE, NULL,NULL,           NULL,        NULL)
ON CONFLICT (symbol, market_type) DO NOTHING;

-- Idempotent initial FX reference rows (marked stale=TRUE until first live FX collector cycle)
INSERT INTO sh_fx_rates (pair_code, rate, daily_change_pct, source_provider, as_of, stale, updated_at)
VALUES
    ('USD_BRL', 5.00000000, 0.0000, 'SEED_REFERENCE', NOW(), TRUE, NOW()),
    ('EUR_BRL', 5.45000000, 0.0000, 'SEED_REFERENCE', NOW(), TRUE, NOW()),
    ('EUR_USD', 1.09000000, 0.0000, 'SEED_REFERENCE', NOW(), TRUE, NOW()),
    ('USD_EUR', 0.91743119, 0.0000, 'SEED_REFERENCE', NOW(), TRUE, NOW())
ON CONFLICT (pair_code) DO NOTHING;
