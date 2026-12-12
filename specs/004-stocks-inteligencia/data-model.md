# Modelo de Dados (Fase 1): Inteligência de Ações Americanas (`004-stocks-inteligencia`)

**Módulo Spring Modulith**: `com.cryptostocks.stocks`  
**Bloco Flyway Exclusivo**: `V040`–`V049` (**7 migrações iniciais `V040`–`V046`** + **3 slots livres reservados `V047`, `V048`, `V049`**; zero colisão com `V001`–`V039` e `V050`–`V079`)  
**Prefixo Exclusivo de Tabelas**: `st_*`  
**Banco**: PostgreSQL 18 + TimescaleDB 2.31.2 (`ddl-auto=validate`, migrações exclusivas via Flyway `13.13.0`)

> **Invariantes Constitucionais de Modelagem (Princípios II e III)**:
> 1. **Zero `DOUBLE PRECISION`/`REAL`**: todos os preços unitários e valores por ação usam `NUMERIC(20, 8)`; capitalização de mercado, volumes financeiros e valores totais usam `NUMERIC(28, 8)`; percentuais, razões (`P/L`, `ROE`, `RSI`, `Yield`, pesos `%`) usam `NUMERIC(10, 4)`; contagens e pontuações inteiras (`0–100`, `1–3`) usam `INTEGER`/`SMALLINT`.
> 2. **UTC Estrito**: todos os instantes usam `TIMESTAMPTZ` em UTC; datas civis (balanços, ex-dividendo, pregões, datas-base 13F) usam `DATE`.
> 3. **Isolamento Modular**: nenhuma chave estrangeira (`FOREIGN KEY`) ou `JOIN` SQL cruza a fronteira do módulo `stocks` para tabelas de outros módulos (`sh_*`, `pf_*`, `rd_*`, `mn_*`, `bb_*`, `ta_*`, `pl_*`).
> 4. **Escopo de Titularidade (`owner_id`)**: todas as tabelas `st_*` armazenam dados públicos compartilhados de mercado americano (*global read model*). Nenhuma entidade pessoal do usuário reside no módulo `stocks` na Fase 1 (carteiras, favoritos e preferências globais pertencem a `portfolio`, `shared` e `platform` com `owner_id UUID NOT NULL` + `FORCE ROW LEVEL SECURITY`).
> 5. **Fronteiras de Propriedade Única (`004` vs. `005`/`006` e `004` vs. `007`)**:
>    - **Notícias (`st_stock_news`)**: propriedade exclusiva de notícias corporativas e específicas por ticker de ações americanas ingeridas via **Finnhub `/company-news`** e **SEC EDGAR `8-K`** — **NUNCA** realiza polling dos feeds RSS macro/cripto nem do Finnhub `/news?category=general,crypto` de propriedade exclusiva de `007-social-noticias-plataforma` (`pl_news_item`), garantindo **zero coleta RSS duplicada**.
>    - **Feriados NYSE/Nasdaq (`st_us_market_holiday`)**: **Fonte Única da Verdade (*Single Source of Truth*)** da plataforma para feriados oficiais e *early closes* (`13:00 ET`) das bolsas americanas, consumida por `005 bubble` e `006 technicalanalysis` exclusivamente via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` — **zero duplicação** de feriados EUA em `bb_*` ou `ta_*`.

---

## 1. Plano de Migrações Flyway (`V040`–`V046` + Slots Reservados `V047`–`V049`)

| Versão | Arquivo SQL | Tabelas / Objetos Criados |
|---|---|---|
| `V040` | `V040__stocks_instruments_quotes_and_freshness.sql` | `st_stock_instrument`, `st_stock_quote_snapshot`, `st_subview_freshness` |
| `V041` | `V041__stocks_ohlcv_daily_hypertable.sql` | `st_stock_ohlcv_daily` (TimescaleDB hypertable, `chunk_time_interval => INTERVAL '90 days'`, compressão por `ticker` após 180 dias, retenção 6 anos) |
| `V042` | `V042__stocks_macro_sectors_and_holidays.sql` | `st_macro_index`, `st_sector_performance`, `st_us_market_holiday` (**Fonte Única da Verdade** de feriados NYSE/Nasdaq com carga inicial 2026–2027 e sessões de fechamento antecipado `13:00 ET`) |
| `V043` | `V043__stocks_qualitative_earnings_and_events.sql` | `st_qualitative_context`, `st_earnings_event`, `st_economic_event`, `st_ipo_event` |
| `V044` | `V044__stocks_news_and_insiders.sql` | `st_stock_news` (corporativas EUA: Finnhub `/company-news` + SEC EDGAR `8-K`), `st_stock_news_ticker`, `st_insider_trade` |
| `V045` | `V045__stocks_funds_13f_etfs_and_dividends.sql` | `st_institutional_fund`, `st_fund_holding`, `st_etf`, `st_etf_constituent`, `st_dividend` |
| `V046` | `V046__stocks_acceleration_reports_and_indexes.sql` | `st_acceleration_card`, `st_daily_report`, índices compostos (`NULLS LAST`) para filtros/ordenação de `Mercado`, índices de busca por `ticker`/`company_name`, carga inicial dos 15 registros de `st_subview_freshness` (13 subvisões + `SHORT_INTEREST`/`IPOS`) e catálogo base de ETFs/setores GICS |
| `V047`–`V049` | *(3 slots livres reservados)* | Reservados para evoluções incrementais futuras do módulo `stocks` sem esgotar a faixa primária |

> **Política Oficial de Evolução Flyway Pós-Faixa**: Ao utilizar os slots `V047`–`V049` em evoluções futuras, qualquer migração adicional do módulo `stocks` após `V049` **DEVE** usar sub-versionamento nativo do Flyway (`V049_1__...`, `V049_2__...`) e **JAMAIS** cruzar para a faixa de outro módulo (`V001`–`V039` ou `V050`–`V079`).

---

## 2. Mapeamento das 15 Entidades da Especificação para o Schema `st_*`

| # | Entidade (`spec.md`) | Tabela(s) / Objeto de Domínio | Persistência |
|---|---|---|---|
| 1 | **Ação Americana** | `st_stock_instrument` + `st_stock_quote_snapshot` + `st_stock_ohlcv_daily` *(hypertable)* | PostgreSQL + TimescaleDB |
| 2 | **Índice Macroeconômico** | `st_macro_index` | PostgreSQL |
| 3 | **Lista de Destaques Diários** | Projeção ordenada sobre `st_stock_quote_snapshot` + `st_stock_instrument` (cacheada em `stocks:overview`) | Materialização em leitura / Cache Caffeine |
| 4 | **Desempenho Setorial** | `st_sector_performance` + vínculo lógico por `sector_code` com `st_stock_instrument` | PostgreSQL |
| 5 | **Contexto Qualitativo da Ação** | `st_qualitative_context` | PostgreSQL (cache 24h por fingerprint) |
| 6 | **Evento de Balanço** | `st_earnings_event` | PostgreSQL |
| 7 | **Notícia de Ações** | `st_stock_news` + `st_stock_news_ticker` | PostgreSQL |
| 8 | **Transação de Insider** | `st_insider_trade` | PostgreSQL |
| 9 | **Fundo Institucional e Posição em Carteira** | `st_institutional_fund` + `st_fund_holding` | PostgreSQL |
| 10 | **ETF e Ação Constituinte** | `st_etf` + `st_etf_constituent` | PostgreSQL |
| 11 | **Registro de Dividendo** | `st_dividend` | PostgreSQL |
| 12 | **Evento Macroeconômico dos EUA** (+ IPOs EUA) | `st_economic_event` + `st_ipo_event` | PostgreSQL |
| 13 | **Cartão de Aceleração** | `st_acceleration_card` | PostgreSQL |
| 14 | **Relatório Diário de Mercado** | `st_daily_report` + `st_us_market_holiday` | PostgreSQL |
| 15 | **Conjunto de Comparação** | Value Object de domínio `ComparisonSet` (`1..3` tickers distintos, estado em URL/query REST) | Transiente / Stateless |
| — | *Telemetria de Degradação Isolada* | `st_subview_freshness` | PostgreSQL |

---

## 3. Especificação Detalhada das Tabelas (`st_*`)

### 3.1 `st_stock_instrument` (Catálogo de Ações Americanas — Top 200 + Sob Demanda)

| Coluna | Tipo PostgreSQL | Restrições / Regras |
|---|---|---|
| `ticker` | `VARCHAR(16)` | `PRIMARY KEY`, uppercase regex `^[A-Z0-9.\-]{1,12}$` (ex.: `NVDA`, `BRK.B`) |
| `company_name` | `VARCHAR(180)` | `NOT NULL` |
| `cik` | `VARCHAR(10)` | `NULL` permitido (10 dígitos com zeros à esquerda para SEC EDGAR) |
| `exchange` | `VARCHAR(16)` | `NOT NULL` (`NYSE`, `NASDAQ`, `AMEX`) |
| `sector_code` | `VARCHAR(32)` | `NOT NULL` (enum canônico GICS, ex.: `INFORMATION_TECHNOLOGY`, `HEALTH_CARE`, `LIFE_SCIENCES`) |
| `sector_name_pt` | `VARCHAR(80)` | `NOT NULL` (rótulo PT-BR padronizado) |
| `industry_name` | `VARCHAR(120)` | `NULL` permitido |
| `ipo_date` | `DATE` | `NULL` permitido (usado no aviso `< 5 anos` do `Panorama de 5 Anos`) |
| `is_top_200` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` |
| `market_cap_rank` | `INTEGER` | `NULL` para ativos fora do Top 200; `CHECK (market_cap_rank > 0)` |
| `is_active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` |
| `last_on_demand_requested_at` | `TIMESTAMPTZ` | `NULL` para Top 200; usado para expirar cache frio de tickers sob demanda |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | `NOT NULL` (UTC) |

### 3.2 `st_stock_quote_snapshot` (Cotação 15m, Fundamentalistas Diários, RSI e Short Interest)

| Coluna | Tipo PostgreSQL | Restrições / Regras |
|---|---|---|
| `ticker` | `VARCHAR(16)` | `PRIMARY KEY REFERENCES st_stock_instrument(ticker)` |
| `price_usd` | `NUMERIC(20, 8)` | `NOT NULL CHECK (price_usd > 0)` |
| `previous_close_usd` | `NUMERIC(20, 8)` | `NOT NULL CHECK (previous_close_usd > 0)` |
| `daily_change_pct` | `NUMERIC(10, 4)` | `NOT NULL` (ex.: `+4.2500` ou `-8.1200`) |
| `price_direction` | `VARCHAR(8)` | `NOT NULL CHECK (price_direction IN ('UP', 'DOWN', 'FLAT'))` |
| `daily_volume` | `NUMERIC(28, 8)` | `NOT NULL CHECK (daily_volume >= 0)` |
| `avg_volume_30d` | `NUMERIC(28, 8)` | `NULL` permitido; `CHECK (avg_volume_30d >= 0)` |
| `dollar_volume_usd` | `NUMERIC(28, 8)` | `NOT NULL CHECK (dollar_volume_usd >= 0)` |
| `market_cap_usd` | `NUMERIC(28, 8)` | `NULL` permitido; `CHECK (market_cap_usd > 0)` |
| `liquidity_tier` | `VARCHAR(16)` | `NOT NULL CHECK (liquidity_tier IN ('MEGA', 'LARGE', 'MID', 'SMALL'))` |
| `low_liquidity_warning` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` (alerta de *small cap*/baixa liquidez em `Maiores Altas`) |
| `change_1h_pct` | `NUMERIC(10, 4)` | `NULL` fora de pregão ou calculado contra snapshot anterior (`005 Bubble`) |
| `change_1w_pct` | `NUMERIC(10, 4)` | `NULL` permitido |
| `change_1m_pct` | `NUMERIC(10, 4)` | `NULL` permitido |
| `change_12m_pct` | `NUMERIC(10, 4)` | `NULL` permitido (empresas com < 12 meses de listagem) |
| `pe_ratio` | `NUMERIC(10, 4)` | **`NULL` quando lucro líquido <= 0** (renderiza `—` / `N/A`) |
| `roe_pct` | `NUMERIC(10, 4)` | **`NULL` quando patrimônio líquido <= 0** (renderiza `—` / `N/A`) |
| `high_52w_usd` | `NUMERIC(20, 8)` | `NULL` permitido |
| `low_52w_usd` | `NUMERIC(20, 8)` | `NULL` permitido |
| `oscillation_1y_pct` | `NUMERIC(10, 4)` | `NULL` permitido (`((high_52w - low_52w) / low_52w) * 100`) |
| `distance_from_high_pct` | `NUMERIC(10, 4)` | `NULL` permitido (`((price - high_52w) / high_52w) * 100`, valor `<= 0`) |
| `rsi_14` | `NUMERIC(10, 4)` | `NULL` se `< 15` pregões; `CHECK (rsi_14 BETWEEN 0 AND 100)` |
| `sma_20_usd` | `NUMERIC(20, 8)` | `NULL` permitido |
| `sma_50_usd` | `NUMERIC(20, 8)` | `NULL` permitido |
| `days_to_next_earnings` | `INTEGER` | **`NULL` quando sem data confirmada** (`CHECK (days_to_next_earnings >= 0)`) |
| `next_earnings_date` | `DATE` | `NULL` permitido |
| `short_interest_pct` | `NUMERIC(10, 4)` | `NULL` permitido (`%` do *float*) |
| `short_ratio_days` | `NUMERIC(10, 4)` | `NULL` permitido (*days to cover*) |
| `dividend_yield_pct` | `NUMERIC(10, 4)` | `NULL` quando não pagadora de dividendos |
| `market_status` | `VARCHAR(16)` | `NOT NULL CHECK (market_status IN ('OPEN', 'PRE_MARKET', 'AFTER_HOURS', 'CLOSED'))` |
| `quote_as_of` | `TIMESTAMPTZ` | `NOT NULL` (UTC) |
| `fundamentals_as_of` | `TIMESTAMPTZ` | `NULL` permitido (UTC) |
| `short_interest_as_of` | `TIMESTAMPTZ` | `NULL` permitido (UTC) |

### 3.3 `st_stock_ohlcv_daily` (TimescaleDB Hypertable — Histórico Diário de 5 Anos)

| Coluna | Tipo PostgreSQL | Restrições / Regras |
|---|---|---|
| `ticker` | `VARCHAR(16)` | `NOT NULL REFERENCES st_stock_instrument(ticker)` |
| `bucket_time` | `TIMESTAMPTZ` | `NOT NULL` (meia-noite UTC da data de pregão; coluna de particionamento TimescaleDB) |
| `trade_date` | `DATE` | `NOT NULL` |
| `open_price` | `NUMERIC(20, 8)` | `NOT NULL CHECK (open_price > 0)` |
| `high_price` | `NUMERIC(20, 8)` | `NOT NULL CHECK (high_price >= open_price AND high_price >= close_price)` |
| `low_price` | `NUMERIC(20, 8)` | `NOT NULL CHECK (low_price > 0 AND low_price <= open_price AND low_price <= close_price)` |
| `close_price` | `NUMERIC(20, 8)` | `NOT NULL CHECK (close_price > 0)` |
| `adjusted_close` | `NUMERIC(20, 8)` | `NOT NULL CHECK (adjusted_close > 0)` (ajustado por splits/dividendos para retornos 5Y e `Comparar`) |
| `volume` | `NUMERIC(28, 8)` | `NOT NULL CHECK (volume >= 0)` |

- **Chave Primária Composta**: `PRIMARY KEY (ticker, bucket_time)` (exigência obrigatória do TimescaleDB incluir a coluna temporal).
- **Políticas TimescaleDB**: `chunk_time_interval => INTERVAL '90 days'`; compressão nativa segmentada por `ticker` ordenada por `bucket_time DESC` após `180 days`; retenção `INTERVAL '6 years'` (garante 5 anos completos + margem para SMA 200 e `006 Análise Técnica`). Nenhuma tabela externa referencia `st_stock_ohlcv_daily` por FK.

### 3.4 `st_macro_index` e `st_sector_performance`

- **`st_macro_index`**:
  - `index_code VARCHAR(16) PRIMARY KEY` (`IBOVESPA`, `SP500`, `NASDAQ`, `USDBRL`)
  - `display_name VARCHAR(64) NOT NULL`
  - `current_value NUMERIC(20, 8) NOT NULL`
  - `daily_change_pct NUMERIC(10, 4) NOT NULL`
  - `unit_currency VARCHAR(8) NOT NULL` (`PTS`, `USD`, `BRL`)
  - `market_status VARCHAR(16) NOT NULL` (`OPEN`, `CLOSED`, `PRE_MARKET`, `AFTER_HOURS`)
  - `reference_as_of TIMESTAMPTZ NOT NULL`
  - `source_name VARCHAR(32) NOT NULL`
- **`st_sector_performance`**:
  - `sector_code VARCHAR(32) NOT NULL`, `period_type VARCHAR(8) NOT NULL CHECK (period_type IN ('DAY', 'WEEK', 'MONTH', 'YEAR'))` — `PRIMARY KEY (sector_code, period_type)`
  - `sector_name_pt VARCHAR(80) NOT NULL`
  - `return_pct NUMERIC(10, 4) NOT NULL`
  - `monitored_stock_count INTEGER NOT NULL CHECK (monitored_stock_count >= 0)` (invariante `FR-005`)
  - `small_sample_warning BOOLEAN NOT NULL` (`monitored_stock_count < 8`)
  - `leader_ticker VARCHAR(16) NULL`, `laggard_ticker VARCHAR(16) NULL`
  - `calculated_as_of TIMESTAMPTZ NOT NULL`

### 3.5 `st_qualitative_context` e `st_earnings_event`

- **`st_qualitative_context`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `snapshot_date DATE NOT NULL`
  - `data_fingerprint CHAR(64) NOT NULL` (hash SHA-256 dos indicadores reais usados na geração)
  - `favor_points JSONB NOT NULL` (array estruturado de 2–4 pontos PT-BR — `Informações a Favor`)
  - `attention_points JSONB NOT NULL` (array estruturado de 2–4 pontos PT-BR — `Pontos de Atenção`)
  - `risk_points JSONB NOT NULL` (array estruturado de 2–4 pontos PT-BR — `Informações de Risco`)
  - `generation_source VARCHAR(24) NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK'))`
  - `non_advisory_disclaimer TEXT NOT NULL`
  - `generated_at TIMESTAMPTZ NOT NULL`, `expires_at TIMESTAMPTZ NOT NULL`
  - `UNIQUE (ticker, snapshot_date)`
- **`st_earnings_event`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `fiscal_quarter VARCHAR(16) NOT NULL` (ex.: `2026Q3`)
  - `fiscal_year SMALLINT NOT NULL`
  - `report_date DATE NOT NULL`
  - `scheduled_at_utc TIMESTAMPTZ NULL`
  - `release_session VARCHAR(8) NOT NULL CHECK (release_session IN ('BMO', 'AMC', 'DMT', 'TBD'))`
  - `status VARCHAR(16) NOT NULL CHECK (status IN ('SCHEDULED', 'REPORTED'))`
  - `eps_estimate NUMERIC(20, 8) NULL`, `eps_actual NUMERIC(20, 8) NULL`, `eps_surprise_pct NUMERIC(10, 4) NULL`
  - `revenue_estimate_usd NUMERIC(28, 8) NULL`, `revenue_actual_usd NUMERIC(28, 8) NULL`, `revenue_surprise_pct NUMERIC(10, 4) NULL`
  - `pre_release_close_usd NUMERIC(20, 8) NULL`, `post_release_price_usd NUMERIC(20, 8) NULL`
  - `price_reaction_pct NUMERIC(10, 4) NULL` (calculado independentemente da surpresa — preserva reação inversa!)
  - `reaction_reference_type VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (reaction_reference_type IN ('PENDING', 'INTRADAY_LATEST', 'CLOSE_TO_CLOSE'))`
  - `updated_at TIMESTAMPTZ NOT NULL`
  - `UNIQUE (ticker, fiscal_quarter)`

### 3.6 `st_stock_news`, `st_stock_news_ticker` e `st_insider_trade`

> **Fronteira de Propriedade de Notícias (`004` vs. `007`)**: `st_stock_news` armazena **exclusivamente** notícias corporativas e fatos relevantes específicos de ações americanas ingeridos via **Finnhub `/company-news`** e **SEC EDGAR `8-K`**. Esta tabela **NÃO** replica nem faz polling dos feeds RSS macro/cripto ou de Finnhub `/news?category=general,crypto` de propriedade exclusiva de `007-social-noticias-plataforma` (`pl_news_item`).

- **`st_stock_news`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `canonical_url_hash CHAR(64) NOT NULL UNIQUE`
  - `title VARCHAR(320) NOT NULL` (sanitizado anti-XSS)
  - `summary TEXT NULL` (sanitizado anti-XSS)
  - `source_name VARCHAR(80) NOT NULL` (`FINNHUB_COMPANY_NEWS`, `SEC_EDGAR_8K` ou publisher informado pelo campo `source` do Finnhub `/company-news`)
  - `external_url TEXT NOT NULL CHECK (external_url ~ '^https://')`
  - `published_at TIMESTAMPTZ NOT NULL`
  - `ingested_at TIMESTAMPTZ NOT NULL`
- **`st_stock_news_ticker`**:
  - `news_id UUID NOT NULL REFERENCES st_stock_news(id) ON DELETE CASCADE`
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `PRIMARY KEY (news_id, ticker)`
- **`st_insider_trade`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `sec_accession_key VARCHAR(128) NOT NULL UNIQUE` (idempotência em reprocessamentos SEC Form 4)
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `insider_name VARCHAR(160) NOT NULL`
  - `executive_role VARCHAR(120) NOT NULL` (ex.: `CEO`, `CFO`, `Director`, `EVP`)
  - `transaction_type VARCHAR(8) NOT NULL CHECK (transaction_type IN ('BUY', 'SELL'))`
  - `shares_quantity NUMERIC(20, 8) NOT NULL CHECK (shares_quantity > 0)`
  - `price_per_share_usd NUMERIC(20, 8) NULL CHECK (price_per_share_usd >= 0)`
  - `total_value_usd NUMERIC(28, 8) NOT NULL CHECK (total_value_usd >= 0)`
  - `transaction_date DATE NOT NULL`
  - `filing_date DATE NOT NULL`
  - `source_name VARCHAR(24) NOT NULL` (`SEC_FORM4`, `FINNHUB`)
  - `ingested_at TIMESTAMPTZ NOT NULL`

### 3.7 `st_institutional_fund` e `st_fund_holding` (Formulário 13F Trimestral)

- **`st_institutional_fund`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `cik VARCHAR(10) NOT NULL UNIQUE`
  - `fund_name VARCHAR(180) NOT NULL`
  - `manager_name VARCHAR(160) NULL`
  - `report_quarter VARCHAR(10) NOT NULL` (ex.: `2026Q3`)
  - `quarter_end_date DATE NOT NULL`
  - `filing_date DATE NOT NULL`
  - `quarterly_return_pct NUMERIC(10, 4) NULL`
  - `total_equity_value_usd NUMERIC(28, 8) NOT NULL CHECK (total_equity_value_usd >= 0)`
  - `total_positions_count INTEGER NOT NULL CHECK (total_positions_count >= 0)`
  - `new_entries_count INTEGER NOT NULL CHECK (new_entries_count >= 0)`
  - `increased_count INTEGER NOT NULL CHECK (increased_count >= 0)`
  - `reduced_or_exited_count INTEGER NOT NULL CHECK (reduced_or_exited_count >= 0)`
  - `lag_disclosure_notice TEXT NOT NULL` (aviso obrigatório de defasagem trimestral 13F)
  - `updated_at TIMESTAMPTZ NOT NULL`
- **`st_fund_holding`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `fund_id UUID NOT NULL REFERENCES st_institutional_fund(id) ON DELETE CASCADE`
  - `report_quarter VARCHAR(10) NOT NULL`
  - `ticker VARCHAR(16) NULL` (vinculado a `st_stock_instrument` quando mapeável por CUSIP/ticker, permitindo clique direto ao `Detalhe da Ação`)
  - `cusip VARCHAR(9) NOT NULL`
  - `issuer_name VARCHAR(180) NOT NULL`
  - `portfolio_weight_pct NUMERIC(10, 4) NOT NULL CHECK (portfolio_weight_pct >= 0 AND portfolio_weight_pct <= 100)`
  - `position_value_usd NUMERIC(28, 8) NOT NULL CHECK (position_value_usd >= 0)`
  - `shares_held NUMERIC(20, 8) NOT NULL CHECK (shares_held >= 0)`
  - `change_type VARCHAR(16) NOT NULL CHECK (change_type IN ('NEW', 'INCREASED', 'REDUCED', 'UNCHANGED', 'EXITED'))`
  - `shares_change_pct NUMERIC(10, 4) NULL`
  - `period_performance_pct NUMERIC(10, 4) NULL`
  - `UNIQUE (fund_id, report_quarter, cusip)`

### 3.8 `st_etf`, `st_etf_constituent` e `st_dividend`

- **`st_etf`**:
  - `ticker VARCHAR(16) PRIMARY KEY`
  - `name VARCHAR(180) NOT NULL`
  - `category VARCHAR(24) NOT NULL CHECK (category IN ('BROAD_INDEX', 'THEMATIC', 'SECTOR'))`
  - `theme_label_pt VARCHAR(80) NOT NULL` (ex.: `Índice Amplo EUA`, `Inteligência Artificial`, `Semicondutores`)
  - `price_usd NUMERIC(20, 8) NOT NULL CHECK (price_usd > 0)`
  - `daily_change_pct NUMERIC(10, 4) NOT NULL`
  - `aum_usd NUMERIC(28, 8) NULL`
  - `expense_ratio_pct NUMERIC(10, 4) NULL`
  - `dividend_yield_pct NUMERIC(10, 4) NULL`
  - `constituents_count INTEGER NOT NULL DEFAULT 0`
  - `quote_as_of TIMESTAMPTZ NOT NULL`, `constituents_as_of TIMESTAMPTZ NULL`
- **`st_etf_constituent`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `etf_ticker VARCHAR(16) NOT NULL REFERENCES st_etf(ticker) ON DELETE CASCADE`
  - `constituent_ticker VARCHAR(16) NOT NULL`
  - `constituent_name VARCHAR(180) NOT NULL`
  - `weight_pct NUMERIC(10, 4) NOT NULL CHECK (weight_pct >= 0 AND weight_pct <= 100)`
  - `shares_held NUMERIC(20, 8) NULL`
  - `as_of_date DATE NOT NULL`
  - `UNIQUE (etf_ticker, constituent_ticker)`
- **`st_dividend`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `ex_dividend_date DATE NOT NULL`
  - `record_date DATE NULL`
  - `payment_date DATE NULL`
  - `declaration_date DATE NULL`
  - `amount_per_share_usd NUMERIC(20, 8) NOT NULL CHECK (amount_per_share_usd > 0)`
  - `annualized_yield_pct NUMERIC(10, 4) NULL CHECK (annualized_yield_pct >= 0)`
  - `frequency VARCHAR(16) NOT NULL CHECK (frequency IN ('MONTHLY', 'QUARTERLY', 'SEMI_ANNUAL', 'ANNUAL', 'SPECIAL'))`
  - `updated_at TIMESTAMPTZ NOT NULL`
  - `UNIQUE (ticker, ex_dividend_date, frequency)`

### 3.9 `st_economic_event` e `st_ipo_event`

- **`st_economic_event`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `event_key VARCHAR(128) NOT NULL UNIQUE`
  - `event_name VARCHAR(200) NOT NULL`
  - `category VARCHAR(48) NOT NULL` (ex.: `INFLATION`, `EMPLOYMENT`, `INTEREST_RATES`, `GDP`, `TREASURY_AUCTION`, `HOUSING`)
  - `event_date DATE NOT NULL`
  - `scheduled_at_utc TIMESTAMPTZ NOT NULL`
  - `importance_level SMALLINT NOT NULL CHECK (importance_level BETWEEN 1 AND 3)` (1 = Baixo, 2 = Médio, 3 = Alto — indicador visual de 3 pontos)
  - `status VARCHAR(16) NOT NULL CHECK (status IN ('SCHEDULED', 'RELEASED'))`
  - `actual_display VARCHAR(48) NULL` (`NULL` enquanto `SCHEDULED` → renderiza `—` / `Aguardando`)
  - `actual_numeric NUMERIC(20, 8) NULL`
  - `forecast_display VARCHAR(48) NULL`
  - `previous_display VARCHAR(48) NULL`
  - `unit_label VARCHAR(24) NULL` (ex.: `%`, `K`, `USD B`)
  - `source_name VARCHAR(24) NOT NULL` (`NASDAQ`, `FRED`)
  - `updated_at TIMESTAMPTZ NOT NULL`
- **`st_ipo_event`** (suporta bloco resumo *Eventos e IPOs EUA* em `Overview`, `FR-007`):
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `ticker VARCHAR(16) NOT NULL`, `company_name VARCHAR(180) NOT NULL`, `exchange VARCHAR(16) NOT NULL`
  - `expected_date DATE NOT NULL`, `price_range_display VARCHAR(48) NULL`, `offer_amount_usd NUMERIC(28, 8) NULL`
  - `status VARCHAR(16) NOT NULL CHECK (status IN ('UPCOMING', 'PRICED', 'WITHDRAWN'))`
  - `updated_at TIMESTAMPTZ NOT NULL`
  - `UNIQUE (ticker, expected_date)`

### 3.10 `st_acceleration_card`, `st_daily_report`, `st_us_market_holiday` e `st_subview_freshness`

- **`st_acceleration_card`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `ticker VARCHAR(16) NOT NULL REFERENCES st_stock_instrument(ticker)`
  - `calculation_date DATE NOT NULL`
  - `score SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 100)`
  - `stage VARCHAR(24) NOT NULL CHECK (stage IN ('EARLY_GREEN', 'HEATED_YELLOW', 'BREAKOUT_ADVANCED'))`
  - `stage_color VARCHAR(16) NOT NULL CHECK (stage_color IN ('GREEN', 'YELLOW', 'CYAN'))`
  - `component_scores_json JSONB NOT NULL` (auditoria determinística dos 5 sub-scores)
  - `explanation_pt_br TEXT NOT NULL`
  - `generation_source VARCHAR(24) NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK'))`
  - `key_metrics_json JSONB NOT NULL`
  - `linked_news_ids JSONB NOT NULL DEFAULT '[]'::jsonb`
  - `non_advisory_disclaimer TEXT NOT NULL`
  - `generated_at TIMESTAMPTZ NOT NULL`
  - `UNIQUE (ticker, calculation_date)`
- **`st_daily_report`**:
  - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
  - `trading_date DATE NOT NULL` (exclusivamente dias úteis de pregão NYSE/Nasdaq)
  - `edition_type VARCHAR(16) NOT NULL CHECK (edition_type IN ('PRE_MARKET', 'MARKET_CLOSE'))`
  - `generated_at_utc TIMESTAMPTZ NOT NULL`
  - `title_pt_br VARCHAR(220) NOT NULL`
  - `executive_summary_pt_br TEXT NOT NULL`
  - `market_indicators_json JSONB NOT NULL` (snapshot dos 4 índices macro + Breadth/Setores no momento da edição)
  - `stock_highlights_json JSONB NOT NULL` (destaques contextualizados de ações)
  - `generation_source VARCHAR(24) NOT NULL CHECK (generation_source IN ('AI_GEMINI', 'AI_OLLAMA', 'DETERMINISTIC_FALLBACK'))`
  - `non_advisory_disclaimer TEXT NOT NULL`
  - `UNIQUE (trading_date, edition_type)`
- **`st_us_market_holiday`** *(criada em `V042__stocks_macro_sectors_and_holidays.sql` — **Fonte Única da Verdade** da plataforma para feriados oficiais NYSE/Nasdaq, consumida por `005 bubble` e `006 technicalanalysis` exclusivamente via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`)*:
  - `holiday_date DATE PRIMARY KEY`
  - `holiday_name VARCHAR(80) NOT NULL`
  - `closure_type VARCHAR(16) NOT NULL CHECK (closure_type IN ('FULL_CLOSE', 'EARLY_CLOSE_1300'))`
- **`st_subview_freshness`**:
  - `subview_key VARCHAR(32) PRIMARY KEY` (`OVERVIEW`, `MARKET`, `TICKER_DETAIL`, `EARNINGS`, `NEWS`, `INSIDERS`, `FUNDS`, `ETFS`, `DIVIDENDS`, `COMPARE`, `ECONOMIC_CALENDAR`, `ACCELERATION`, `REPORTS`, `SHORT_INTEREST`, `IPOS`)
  - `cadence_tier VARCHAR(24) NOT NULL CHECK (cadence_tier IN ('INTRADAY_15M', 'DAILY', 'QUARTERLY_13F', 'WEEKDAY_TWICE'))`
  - `status VARCHAR(16) NOT NULL CHECK (status IN ('FRESH', 'STALE', 'DEGRADED'))`
  - `last_valid_as_of_utc TIMESTAMPTZ NULL` (exposto como `lastValidAsOfUtc` + `stale = (status != 'FRESH')` para *stale-while-revalidate* isolado por subvisão)
  - `last_attempt_at TIMESTAMPTZ NOT NULL`
  - `active_provider VARCHAR(48) NOT NULL` (ex.: `YAHOO_BATCH`, `FINNHUB_FALLBACK`, `SEC_EDGAR`, `FRED_FALLBACK`, `NASDAQ_PUBLIC`, `STALE_CACHE`)
  - `user_notice_pt_br VARCHAR(300) NULL` (mensagem amigável isolada à subvisão; nunca contém stack trace)

---

## 4. Regras de Validação e Máquinas de Estado

### 4.1 Transições de Estado de `st_earnings_event` e `st_economic_event`
1. **`SCHEDULED` → `REPORTED` / `RELEASED`**:
   - Enquanto `SCHEDULED`: `eps_actual`, `eps_surprise_pct`, `price_reaction_pct` e `actual_display` **DEVEM** ser `NULL` (exibidos como `—` ou `Aguardando`).
   - Ao receber divulgação oficial: transita para `REPORTED`/`RELEASED`, calcula `eps_surprise_pct` em `BigDecimal` (quando `eps_estimate != 0`), atualiza `reaction_reference_type` para `INTRADAY_LATEST` durante o pregão de referência e consolida definitivamente para `CLOSE_TO_CLOSE` após o fechamento regular.
2. **Transição de Estado de `st_subview_freshness`**:
   - `FRESH` → `STALE` quando a janela de cadência expira sem nova coleta bem-sucedida (`> 30 min` para `INTRADAY_15M` em pregão, `> 36h` para `DAILY`, `> 110 dias` para `QUARTERLY_13F`) ou quando o fallback (ex.: Finnhub/FRED) serve cobertura parcial; `stale = true` com `last_valid_as_of_utc` preservado.
   - `FRESH`/`STALE` → `DEGRADED` quando o `CircuitBreaker` do provedor primário (ex.: Yahoo Finance `403`/`429` ou `api.nasdaq.com` `403`/`429`) e do fallback abrem consecutivamente; a última leitura válida permanece servida via PostgreSQL/Caffeine (*stale-while-revalidate*) com `stale = true` e `last_valid_as_of_utc` intacto.
   - `STALE`/`DEGRADED` → `FRESH` automaticamente na primeira coleta bem-sucedida subsequente.

### 4.2 Regras de `NULL` → `—`/`N/A` e Ordenação Estável (`FR-011`)
- `pe_ratio = NULL` quando `EPS TTM <= 0`; `roe_pct = NULL` quando `Patrimônio Líquido <= 0`; `dividend_yield_pct = NULL` quando não pagadora; `days_to_next_earnings = NULL` quando sem data confirmada.
- Todos os índices de ordenação de `st_stock_quote_snapshot` (`V046__stocks_acceleration_reports_and_indexes.sql`) são declarados com `NULLS LAST` (ex.: `CREATE INDEX idx_st_quote_pe_asc ON st_stock_quote_snapshot (pe_ratio ASC NULLS LAST);`), e o construtor de consultas da tabela `Mercado` injeta `NULLS LAST` em 100% das cláusulas `ORDER BY` derivadas do parâmetro padrão `sort=<campo>,<asc|desc>` validado por enum allowlist (`MarketSortField`).

### 4.3 Value Object `ComparisonSet` (Entidade 15)
- **Invariantes**:
  - `1 <= tickers.size() <= 3` (rejeita `0` ou `>= 4` com erro de domínio `COMPARE_LIMIT_EXCEEDED` → HTTP `422`).
  - Todos os tickers normalizados em `UPPERCASE` e estritamente distintos (rejeita duplicatas com `DUPLICATE_TICKER_IN_COMPARE` → HTTP `422`).
  - Cada ticker corresponde a `^[A-Z0-9.\-]{1,12}$` e deve existir em `st_stock_instrument` (ou ser resolvido via lookup sob demanda rate-limited).
