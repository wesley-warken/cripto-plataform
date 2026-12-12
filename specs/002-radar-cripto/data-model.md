# Modelo de Dados: Radar Cripto — Triagem Técnica Multi-Indicadores

**Feature**: `002-radar-cripto`  
**Módulo Spring Modulith**: `com.cryptostocks.radar`  
**Faixa Flyway Reservada**: `V020` – `V029` (zero colisão com demais módulos)  
**Prefixo Exclusivo de Tabelas**: `rd_*`  
**SGBD**: PostgreSQL `18` + TimescaleDB `2.31.2` (`ddl-auto=validate`)

---

## 1. Princípios de Modelagem e Isolamento

1. **Zero Ponto Flutuante Binário (Princípio II — NON-NEGOTIABLE)**: todas as colunas numéricas utilizam exclusivamente `NUMERIC(20,8)` (preços unitários, OHLC, níveis de Supertrend, Pivot Points `S1–S3`/`R1–R3`, MACD), `NUMERIC(28,8)` (capitalização de mercado, volumes financeiros/base), `NUMERIC(12,4)` (variações percentuais) ou `NUMERIC(8,4)` (osciladores RSI/Estocástico e dominância %). Nenhuma coluna utiliza `DOUBLE PRECISION` ou `REAL`.
2. **Tempo Estrito em UTC**: todas as marcas temporais utilizam `TIMESTAMPTZ` em UTC (`Instant` em Java com `Clock` injetável).
3. **Isolamento Modular (Princípio I — Gate G1)**: o módulo `radar` possui **zero chaves estrangeiras SQL e zero `JOIN`s** apontando para tabelas de outros módulos (`sh_*`, `pf_*`, `mn_*`, `st_*`, `bb_*`, `ta_*`, `pl_*`).
4. **Titularidade (`owner_id` + RLS — Gate G3)**:
   - As tabelas `rd_*` armazenam exclusivamente **dados de mercado compartilhados** (universo Top 250, candles OHLCV, indicadores técnicos e macroeconômicos), portanto não possuem `owner_id`.
   - **Favoritos Unificados de Cripto (`FR-007`)** e **Preferência de Moeda (`USD`/`BRL`/`EUR`)** são entidades pertencentes ao usuário e são acessadas exclusivamente por meio das portas do kernel aberto `shared` (`com.cryptostocks.shared.port.FavoritePort` sobre `sh_user_favorites` `V006` e `com.cryptostocks.shared.port.CurrencyPreferencePort` implementada via DIP por `platform`), mantendo `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` + PostgreSQL `FORCE ROW LEVEL SECURITY` e zero dependência direta de `radar` sobre `portfolio` ou `platform`.

---

## 2. Plano de Migrações Flyway (`V020` – `V029`)

| Versão | Arquivo SQL | Responsabilidade |
|---|---|---|
| **`V020`** | `V020__radar_create_assets_and_cycles.sql` | Cria `rd_asset` (catálogo Top 250 incluindo stablecoins) e `rd_cycle_execution` (auditoria dos ciclos de 5 min), índices de busca/rank e constraints. |
| **`V021`** | `V021__radar_create_ohlcv_hypertable.sql` | Cria `rd_ohlcv_candle` como **TimescaleDB hypertable** particionada por `open_time` (`14 days`), política de compressão colunar (`30 days`, segmentada por `symbol, timeframe`) e política de retenção escalonada (`180 days` intradiário `1h`/`4h`; `14 days` cache `30m`; `5 years` `1d`/`1w`). |
| **`V022`** | `V022__radar_create_macro_indicators.sql` | Cria `rd_macro_indicator` (4 indicadores persistentes do cabeçalho macro, pré-populados com estado inicial `UNAVAILABLE`) e `rd_macro_indicator_history` (hypertable `30 days`, retenção `365 days`). |
| **`V023`** | `V023__radar_create_asset_snapshots.sql` | Cria `rd_asset_snapshot` (modelo de leitura quente consolidando todas as 11 visões técnicas para Top 250) com `CHECK` constraints de domínio e índices compostos para filtros/ordenações `< 20 ms`. |
| **`V024`** | `V024__radar_create_indicator_history_hypertable.sql` | Cria `rd_indicator_history` como **TimescaleDB hypertable** (`chunk_time_interval => INTERVAL '7 days'`, compressão `14 days`, retenção `90 days`) para rastreio determinístico de transições de tendência (`Alta → Alta Forte`), desempate de `Supertrend` e auditoria. |
| `V025`–`V029` | *(Reservado — 5 slots livres)* | Espaço livre reservado exclusivamente no bloco primário do módulo `radar`. |
| `V029_1`, `V029_2`, ... | *(Política Pós-Faixa)* | Sub-versões Flyway obrigatórias após esgotamento de `V029`. |

> **Política Oficial de Evolução Pós-Faixa Flyway**: O módulo `002 radar` possui o bloco primário exclusivo **`V020`–`V029`** (atualmente `V020`–`V024` utilizadas, restando **`5` slots livres** `V025`–`V029`). Assim que o bloco primário `V020`–`V029` for integralmente esgotado, todas as migrações futuras do módulo **DEVEM** utilizar sub-versões Flyway (`V029_1__...`, `V029_2__...`, etc.) e **NUNCA** podem cruzar para `V030`+ (reservada a `003 monitor`) ou para a faixa de qualquer outro módulo.

---

## 3. Diagrama Entidade-Relacionamento (`rd_*`)

```mermaid
erDiagram
    rd_asset ||--o{ rd_ohlcv_candle : "possui series OHLCV"
    rd_asset ||--o| rd_asset_snapshot : "possui snapshot atual"
    rd_asset ||--o{ rd_indicator_history : "registra historico"
    rd_cycle_execution ||--o{ rd_asset_snapshot : "produz lote 5m"
    rd_cycle_execution ||--o{ rd_indicator_history : "audita transicoes"
    rd_macro_indicator ||--o{ rd_macro_indicator_history : "registra serie 15m"
```

---

## 4. Definição Detalhada das Entidades e Tabelas

### 4.1 `rd_asset` — Ativo Cripto Monitorado (Universo Top 250)

Armazena os metadados cadastrais, posição de capitalização de mercado (`Rank`), última cotação spot (`60s`) e classificação explícita de stablecoins (preservadas conforme `FR-021`).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `symbol` | `VARCHAR(20)` | `PRIMARY KEY`, `CHECK (symbol ~ '^[A-Z0-9]{1,20}$')` | Ticker canônico em maiúsculas (`BTC`, `ETH`, `SOL`, `USDT`, `USDC`, `PYUSD`). |
| `name` | `VARCHAR(120)` | `NOT NULL` | Nome legível do ativo (`Bitcoin`, `Tether`, `USD Coin`). |
| `coingecko_id` | `VARCHAR(100)` | `UNIQUE` | Identificador canônico no CoinGecko (`bitcoin`, `tether`, `paypal-usd`). |
| `binance_symbol` | `VARCHAR(24)` | `NULL` | Par primário na Binance (`BTCUSDT`, `USDCUSDT`); `NULL` se ativo só existe fora da Binance. |
| `is_stablecoin` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Marca explicitamente stablecoins (`USDT`, `USDC`, `PYUSD`, `DAI`, `FDUSD`, etc.) preservadas nas listagens (`FR-021`). |
| `market_cap_rank` | `INTEGER` | `NOT NULL`, `CHECK (market_cap_rank >= 1)` | Posição de capitalização de mercado (`Rank`, ex.: `1`..`250`). |
| `market_cap_usd` | `NUMERIC(28,8)` | `NOT NULL`, `CHECK (market_cap_usd >= 0)` | Capitalização de mercado em USD. |
| `current_price_usd` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (current_price_usd >= 0)` | Último preço spot em USD (atualizado a cada `60s`). |
| `volume_24h_usd` | `NUMERIC(28,8)` | `NOT NULL DEFAULT 0` | Volume negociado nas últimas 24h em USD. |
| `price_change_pct_24h` | `NUMERIC(12,4)` | `NULL` | Variação percentual spot em 24h. |
| `price_decimal_places` | `SMALLINT` | `NOT NULL DEFAULT 2`, `CHECK (price_decimal_places BETWEEN 2 AND 8)` | Precisão decimal adaptativa (`FR-026`): `>= 2` para `>= $1,00` e até `8` para `< $1,00`. |
| `in_top_250` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Indica se o ativo integra o corte ativo das Top 250 na última coleta CoinGecko. |
| `quote_source` | `VARCHAR(20)` | `NOT NULL` (`BINANCE`, `COINGECKO`) | Fonte primária da última cotação válida. |
| `quote_as_of` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC da última cotação válida. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC da última atualização do registro. |

**Índices**:
- `idx_rd_asset_active_rank ON rd_asset (in_top_250, market_cap_rank ASC)`
- `idx_rd_asset_name_lower ON rd_asset (LOWER(name))` (suporte à busca rápida por nome/ticker)

---

### 4.2 `rd_cycle_execution` — Ciclo de Processamento do Radar (Cadência 5 min)

Controla a execução determinística do ciclo de 5 minutos, provê métricas de saúde/cota e sustenta a publicação transacional de `RadarCycleCompletedEvent`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `cycle_id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único do ciclo. |
| `started_at` | `TIMESTAMPTZ` | `NOT NULL` | Início do ciclo em UTC. |
| `completed_at` | `TIMESTAMPTZ` | `NULL` | Conclusão em UTC. |
| `status` | `VARCHAR(24)` | `NOT NULL`, `CHECK (status IN ('RUNNING','COMPLETED','PARTIAL_DEGRADED','FAILED'))` | Estado final do ciclo. |
| `assets_processed` | `INTEGER` | `NOT NULL DEFAULT 0` | Quantidade de ativos Top 250 calculados no ciclo. |
| `assets_degraded` | `INTEGER` | `NOT NULL DEFAULT 0` | Quantidade de ativos mantidos em `STALE` por rate limit/indisponibilidade. |
| `binance_weight_used` | `INTEGER` | `NULL` | Último valor observado de `X-MBX-USED-WEIGHT-1M`. |
| `as_of` | `TIMESTAMPTZ` | `NOT NULL` | Marca temporal efetiva do snapshot produzido. |
| `error_summary` | `VARCHAR(500)` | `NULL` | Resumo sanitizado sem segredos em caso de degradação parcial/falha. |

**Máquina de Estados de Ciclo**:
- `RUNNING` → `COMPLETED` (100% dos ativos atualizados com dados frescos; publica `RadarCycleCompletedEvent`).
- `RUNNING` → `PARTIAL_DEGRADED` (parte dos ativos mantida em *stale-while-revalidate* devido a rate limit ou timeout; publica `RadarCycleCompletedEvent` com `assetsDegraded > 0`).
- `RUNNING` → `FAILED` (falha crítica irrecuperável; mantém último snapshot válido anterior em `rd_asset_snapshot` como `STALE` e não substitui dados válidos por vazios).

---

### 4.3 `rd_ohlcv_candle` — Séries Históricas OHLCV *(TimescaleDB Hypertable)*

Fonte central de candles OHLCV para o motor técnico do Radar (`002`), gráfico inline (`002`/`003`) e lote diário determinístico das 07:00 (`006`).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `symbol` | `VARCHAR(20)` | `NOT NULL`, `FK → rd_asset(symbol)` *(outbound FK permitida pelo TimescaleDB)* | Símbolo canônico do ativo. |
| `timeframe` | `VARCHAR(4)` | `NOT NULL`, `CHECK (timeframe IN ('30m','1h','4h','1d','1w'))` | Tempo gráfico da barra. |
| `open_time` | `TIMESTAMPTZ` | `NOT NULL` | Abertura exata da barra em UTC (coluna de particionamento TimescaleDB). |
| `close_time` | `TIMESTAMPTZ` | `NOT NULL` | Fechamento exato da barra em UTC. |
| `open_price` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (open_price >= 0)` | Preço de abertura em USD. |
| `high_price` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (high_price >= open_price AND high_price >= close_price AND high_price >= low_price)` | Máxima da barra em USD. |
| `low_price` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (low_price >= 0 AND low_price <= open_price AND low_price <= close_price)` | Mínima da barra em USD. |
| `close_price` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (close_price >= 0)` | Preço de fechamento em USD. |
| `volume_base` | `NUMERIC(28,8)` | `NOT NULL DEFAULT 0` | Volume negociado no ativo base. |
| `volume_quote_usd` | `NUMERIC(28,8)` | `NOT NULL DEFAULT 0` | Volume financeiro equivalente em USD. |
| `is_closed` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | `TRUE` para barra fechada autoritativa; `FALSE` para barra corrente em formação. |
| `source` | `VARCHAR(20)` | `NOT NULL` (`BINANCE`, `COINGECKO`, `SYNTHETIC_STABLE`) | Origem do candle. |
| `ingested_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC da ingestão. |

**Chave Primária e Políticas TimescaleDB**:
- `PRIMARY KEY (symbol, timeframe, open_time)` *(inclui obrigatoriamente a coluna temporal `open_time`)*.
- `SELECT create_hypertable('rd_ohlcv_candle', by_range('open_time', INTERVAL '14 days'));`
- **Compressão colunar**: `timescaledb.compress`, `compress_segmentby = 'symbol, timeframe'`, `compress_orderby = 'open_time DESC'`, acionada após `INTERVAL '30 days'`.
- **Retenção automatizada**: job de limpeza controlada por timeframe (mantendo `14 days` para cache `30m`, `180 days` para `1h`/`4h` e `5 years` para `1d`/`1w` via `add_retention_policy` global de 5 anos + expurgo seletivo semanal de `30m`/`1h`/`4h`).
- **Regra TimescaleDB**: nenhuma tabela referencia `rd_ohlcv_candle` por FK de entrada.

---

### 4.4 `rd_macro_indicator` e `rd_macro_indicator_history` — Cabeçalho Macro Persistente (Cadência 15 min)

#### `rd_macro_indicator` (exatamente 4 linhas ativas)

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `indicator_key` | `VARCHAR(32)` | `PRIMARY KEY`, `CHECK (indicator_key IN ('BTC_DAILY_SENTIMENT','BTC_DOMINANCE','USD_TREND','GOLD_TREND'))` | Chave canônica do indicador macro. |
| `display_label` | `VARCHAR(64)` | `NOT NULL` | Rótulo PT-BR (`Sentimento Diário do Bitcoin`, `Dominância do Bitcoin (%)`, `Tendência do Dólar (USD)`, `Tendência do Ouro`). |
| `numeric_value` | `NUMERIC(20,8)` | `NULL` | Valor numérico atual (ex.: `64.00000000` para F&G, `57.42000000` para Dominância %, índice DXY/XAU). |
| `unit` | `VARCHAR(16)` | `NOT NULL` (`INDEX_0_100`, `PERCENT`, `INDEX_POINTS`, `USD_OZ`) | Unidade de medida. |
| `classification` | `VARCHAR(32)` | `NULL` | Classificação categórica (`MEDO_EXTREMO`..`GANANCIA_EXTREMA` ou `ALTA_FORTE`..`BAIXA_FORTE`). |
| `change_pct_24h` | `NUMERIC(12,4)` | `NULL` | Variação percentual 24h do indicador, quando aplicável. |
| `status` | `VARCHAR(16)` | `NOT NULL`, `CHECK (status IN ('FRESH','STALE','UNAVAILABLE'))` | Estado de disponibilidade individual (`FR-002`). |
| `source_provider` | `VARCHAR(32)` | `NULL` | Provedor da última leitura válida (`ALTERNATIVE_ME`, `COINGECKO`, `YAHOO_FINANCE`, `BINANCE_PAXG`, `FRED`). |
| `source_as_of` | `TIMESTAMPTZ` | `NULL` | Instante UTC da última leitura válida conhecida. |
| `last_attempt_at` | `TIMESTAMPTZ` | `NULL` | Instante UTC da última tentativa de atualização. |
| `last_error_code` | `VARCHAR(48)` | `NULL` | Código sanitizado do último erro (ex.: `RATE_LIMITED`, `TIMEOUT`). |

#### `rd_macro_indicator_history` *(TimescaleDB Hypertable)*
Armazena `(indicator_key, observed_at)` PK, `numeric_value NUMERIC(20,8)`, `classification VARCHAR(32)`, `source_provider VARCHAR(32)` (`chunk_time_interval => INTERVAL '30 days'`, retenção `365 days`) para auditoria e cálculo de delta 24h.

**Máquina de Estados por Indicador Macro (`FR-002`)**:
- Estado inicial sem coleta prévia: `UNAVAILABLE` (`numeric_value = NULL`, `source_as_of = NULL`).
- Coleta bem-sucedida: transiciona para `FRESH`, atualiza `numeric_value`, `classification`, `source_as_of`, limpa `last_error_code`.
- Falha ou rate limit com leitura prévia válida: transiciona para `STALE`, **preserva integralmente** `numeric_value`, `classification` e `source_as_of` originais, grava `last_error_code` — afetando exclusivamente esse indicador.

---

### 4.5 `rd_asset_snapshot` — Snapshot Consolidado das 11 Visões Técnicas (Top 250)

Tabela materializada de leitura rápida (máximo ~250 linhas ativas simultâneas; cabe integralmente nos buffers do PostgreSQL e no cache L1 Caffeine). Cada coluna técnica é **anulável (`NULL`)** para representar deterministicamente histórico insuficiente (`—` conforme `FR-026`), permitindo renderização intacta das demais colunas e ordenação `NULLS LAST` (`FR-006`).

#### Bloco A — Identificação, Liquidez e Metadados de Frescor
| Coluna | Tipo PostgreSQL | Restrições | Visão / Uso |
|---|---|---|---|
| `symbol` | `VARCHAR(20)` | `PRIMARY KEY`, `FK → rd_asset(symbol)` | Todas (1–11) |
| `cycle_id` | `UUID` | `NOT NULL`, `FK → rd_cycle_execution(cycle_id)` | Rastreabilidade |
| `name` | `VARCHAR(120)` | `NOT NULL` | Denormalizado para busca/ordenação em 1 query |
| `is_stablecoin` | `BOOLEAN` | `NOT NULL` | Preservação explícita (`FR-021`) |
| `market_cap_rank` | `INTEGER` | `NOT NULL` | Coluna `Rank` (`FR-009`) |
| `current_price_usd` | `NUMERIC(20,8)` | `NOT NULL` | Preço de referência (`USD`) |
| `market_cap_usd` | `NUMERIC(28,8)` | `NOT NULL` | Usado por `003` (`> $1B`) e `005` Bubble |
| `volume_24h_usd` | `NUMERIC(28,8)` | `NOT NULL` | Liquidez / `005` Bubble |
| `price_decimal_places` | `SMALLINT` | `NOT NULL` (`2..8`) | Precisão adaptativa (`FR-026`) |
| `data_status` | `VARCHAR(16)` | `NOT NULL` (`FRESH`, `STALE`) | Degradação graciosa (`FR-009`) |
| `as_of` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp UTC da última leitura válida |

#### Bloco B — Visão 1 (`BTC x ALT`), Visão 2 (`Performance`) e Variações Intradiárias (`003` / `005`)
| Coluna | Tipo PostgreSQL | Descrição |
|---|---|---|
| `btc_rel_1h`, `btc_rel_1d`, `btc_rel_7d`, `btc_rel_30d`, `btc_rel_120d` | `NUMERIC(12,4) NULL` | Variação percentual relativa ao BTC nas 5 janelas (`FR-012`). |
| `price_change_1h_pct`, `price_change_4h_pct` | `NUMERIC(12,4) NULL` | Variação percentual intradiária em USD nas janelas `1h` e `4h` (reusada pelos presets de `003 monitor` — `Queda de 1h`, `Ascensão de Preço 4h` — e `005 bubble` sem chamadas HTTP extras). |
| `perf_1d`, `perf_1w`, `perf_1m`, `perf_3m`, `perf_6m`, `perf_1y` | `NUMERIC(12,4) NULL` | Retornos percentuais nas 6 janelas (`FR-013`). |

#### Bloco C — Visão 3 (`Tendências` — também exibida em `Performance` e reusada por `003`)
Domínio enum de estado: `CHECK (... IN ('ALTA_FORTE','ALTA','NEUTRA','BAIXA','BAIXA_FORTE'))`.

| Coluna | Tipo PostgreSQL | Descrição |
|---|---|---|
| `trend_1h`, `trend_1h_prev` | `VARCHAR(16) NULL` | Estado atual e estado anterior da tendência em `1h` (sustenta os presets `Mudança de Tendência Alta/Baixa 1h` em `003 monitor` sem chamadas HTTP extras). |
| `trend_1h_transition` | `VARCHAR(40) NULL` | Código de direção de transição em `1h` (ex.: `NEUTRA_TO_ALTA`, `ALTA_TO_BAIXA`, `STABLE_ALTA`). |
| `trend_short_term`, `trend_medium_term`, `trend_long_term` | `VARCHAR(16) NULL` | Estado atual nos 3 horizontes (`FR-014`). |
| `trend_short_prev`, `trend_medium_prev`, `trend_long_prev` | `VARCHAR(16) NULL` | Estado anterior relevante para composição de transição. |
| `trend_short_transition`, `trend_medium_transition`, `trend_long_transition` | `VARCHAR(40) NULL` | Código de direção de transição (ex.: `ALTA_TO_ALTA_FORTE`, `NEUTRA_TO_ALTA`, `STABLE_ALTA`, `FR-015`). |

#### Bloco D — Visão 4 (`RSI`) e Visão 5 (`Estocástico`)
Domínio enum de zona: `CHECK (... IN ('SOBREVENDIDO','NEUTRO','SOBRECOMPRADO'))`.

| Coluna | Tipo PostgreSQL | Descrição |
|---|---|---|
| `rsi_1h`, `rsi_ma_1h`, `rsi_4h`, `rsi_ma_4h`, `rsi_1d`, `rsi_ma_1d`, `rsi_1w`, `rsi_ma_1w` | `NUMERIC(8,4) NULL` | 8 colunas numéricas do RSI(14) e sua média móvel (`FR-016`). |
| `rsi_1h_zone`, `rsi_4h_zone`, `rsi_1d_zone`, `rsi_1w_zone` | `VARCHAR(16) NULL` | Classificação determinística `< 30` / `30–70` / `> 70` (`FR-017`). |
| `stoch_fast_value`, `stoch_slow_value` | `NUMERIC(8,4) NULL` | Valores numéricos independentes do Estocástico Rápido e Lento (`FR-018`). |
| `stoch_fast_status`, `stoch_slow_status` | `VARCHAR(16) NULL` | Status independentes (`SOBREVENDIDO`, `NEUTRO`, `SOBRECOMPRADO`). |

#### Bloco E — Visão 6 (`Supertrend`), Visão 7 (`Volume de Atenção`), Visão 8 (`MACD`) e Visão 9 (`Bollinger`)
| Coluna | Tipo PostgreSQL | Restrições / Descrição |
|---|---|---|
| `supertrend_1h_dir`, `supertrend_4h_dir`, `supertrend_1d_dir`, `supertrend_1w_dir` | `VARCHAR(8) NULL` | `CHECK (... IN ('ALTA','BAIXA'))` (`FR-019`). |
| `supertrend_1h_flip_price`, `supertrend_4h_flip_price`, `supertrend_1d_flip_price`, `supertrend_1w_flip_price` | `NUMERIC(20,8) NULL` | Preço exato de virada em USD (`FR-019`, `FR-026`). |
| `daily_signed_change_pct`, `daily_abs_change_pct`, `avg_10d_abs_change_pct`, `attention_volume_ratio` | `NUMERIC(12,4) NULL` | Variação diária assinada/absoluta, média 10 barras e razão (`FR-020`). |
| `attention_volume_triggered` | `BOOLEAN NOT NULL DEFAULT FALSE` | `TRUE` quando `attention_volume_ratio >= 2.0000`. |
| `attention_volume_direction` | `VARCHAR(12) NULL` | `CHECK (... IN ('POSITIVO','NEGATIVO'))` (`FR-020`). |
| `macd_line`, `macd_signal_line`, `macd_histogram` | `NUMERIC(20,8) NULL` | Valores exatos do MACD `(12, 26, 9)` (`FR-021`). |
| `macd_status` | `VARCHAR(12) NULL` | `CHECK (... IN ('POSITIVO','NEGATIVO'))` (`FR-021`). |
| `bb_upper_price`, `bb_middle_price`, `bb_lower_price` | `NUMERIC(20,8) NULL` | Bandas de Bollinger diárias `(20, 2.0σ)`. |
| `bb_upper_position`, `bb_lower_position` | `VARCHAR(8) NULL` | `CHECK (... IN ('ACIMA','ABAIXO'))` — posição em relação às bandas superior e inferior (`FR-022`). |

#### Bloco F — Visão 10 (`SMA / EMA`) e Visão 11 (`Suportes e Resistências`)
Domínio enum de alinhamento: `CHECK (... IN ('ACIMA','ABAIXO'))`.

| Coluna | Tipo PostgreSQL | Descrição |
|---|---|---|
| `sma_9_vs_12`, `sma_9_vs_26`, `sma_9_vs_50`, `sma_9_vs_100` | `VARCHAR(8) NULL` | Alinhamento SMA 9 frente a 12, 26, 50, 100 (`FR-023`). |
| `ema_9_vs_12`, `ema_9_vs_26`, `ema_9_vs_50`, `ema_9_vs_100` | `VARCHAR(8) NULL` | Alinhamento EMA 9 frente a 12, 26, 50, 100 (`FR-023`). |
| `ema_12_vs_50_1h`, `ema_12_vs_50_4h`, `ema_12_vs_50_1d` | `VARCHAR(8) NULL` | Cruzamento `EMA 12 x EMA 50` em `1h`, `4h`, `Diário` (`FR-024`). |
| `pivot_point`, `support_1`, `support_2`, `support_3`, `resistance_1`, `resistance_2`, `resistance_3` | `NUMERIC(20,8) NULL` | **Pivot Points Clássicos (base diária anterior)** (`FR-025`). Constraint de integridade: quando não nulos, `support_3 <= support_2 AND support_2 <= support_1 AND support_1 <= pivot_point AND pivot_point <= resistance_1 AND resistance_1 <= resistance_2 AND resistance_2 <= resistance_3`. |

**Índices de Desempenho em `rd_asset_snapshot`**:
- `idx_rd_snap_rank ON rd_asset_snapshot (market_cap_rank ASC)`
- `idx_rd_snap_trend_short ON rd_asset_snapshot (trend_short_term, market_cap_rank ASC)`
- `idx_rd_snap_rsi_4h_1d ON rd_asset_snapshot (rsi_4h, rsi_1d, market_cap_rank ASC)`
- `idx_rd_snap_attention ON rd_asset_snapshot (attention_volume_triggered, attention_volume_ratio DESC NULLS LAST)`
- `idx_rd_snap_macd ON rd_asset_snapshot (macd_status, market_cap_rank ASC)`
- `idx_rd_snap_supertrend ON rd_asset_snapshot (supertrend_1d_dir, supertrend_4h_dir, market_cap_rank ASC)`

---

### 4.6 `rd_indicator_history` — Histórico de Estados e Transições *(TimescaleDB Hypertable)*

Preserva pontos históricos compactos por ciclo para sustentar transições de tendência (`Alta → Alta Forte`), desempate determinístico de `Supertrend` após reinícios e auditoria de sinal.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `symbol` | `VARCHAR(20)` | `NOT NULL`, `FK → rd_asset(symbol)` | Símbolo do ativo. |
| `recorded_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC do snapshot (chave de particionamento). |
| `cycle_id` | `UUID` | `NOT NULL` | Identificador do ciclo produtor. |
| `current_price_usd` | `NUMERIC(20,8)` | `NOT NULL` | Preço no instante do cálculo. |
| `trend_1h`, `trend_short_term`, `trend_medium_term`, `trend_long_term` | `VARCHAR(16) NULL` | Estados de tendência observados (`1h` e horizontes Curto/Médio/Longo). |
| `supertrend_1h_dir`, `supertrend_4h_dir`, `supertrend_1d_dir`, `supertrend_1w_dir` | `VARCHAR(8) NULL` | Direções de Supertrend observadas. |
| `macd_status` | `VARCHAR(12) NULL` | Status MACD observado (suporte ao desempate exato). |
| `rsi_4h`, `rsi_1d` | `NUMERIC(8,4) NULL` | Leituras de RSI de referência. |

- `PRIMARY KEY (symbol, recorded_at)`
- `SELECT create_hypertable('rd_indicator_history', by_range('recorded_at', INTERVAL '7 days'));`
- Compressão após `14 days` (`segmentby = 'symbol'`, `orderby = 'recorded_at DESC'`); retenção `90 days`.

---

## 5. Regras de Validação e Invariantes de Domínio

1. **Invariante de Limiar RSI (`FR-017`)**: `rsi < 30 → SOBREVENDIDO`; `30 <= rsi <= 70 → NEUTRO`; `rsi > 70 → SOBRECOMPRADO`.
2. **Invariante de Empate Supertrend (`FR-019`)**: `currentPrice.compareTo(flipPrice) == 0` **nunca** inverte a direção; reutiliza `previousDirection` do último registro em `rd_asset_snapshot`/`rd_indicator_history`.
3. **Invariante de Volume de Atenção (`FR-020`)**: exige `avg10dAbsChangePct > 0` e `>= 10` barras anteriores válidas; `triggered = (ratio >= 2.0000)`.
4. **Invariante de Pivot Points Clássicos (`FR-025`)**: para qualquer barra diária fechada com `low <= close <= high`, o domínio e a constraint SQL garantem `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3`.
5. **Invariante de Precisão Adaptativa (`FR-026`)**: `price_decimal_places` garante no mínimo `2` casas para valores `>= $1,00` e entre `4` e `8` casas significativas para valores `< $1,00` sem colapsar níveis adjacentes.
6. **Invariante de Indisponibilidade Parcial (`FR-026`, `FR-006`)**: colunas sem histórico suficiente são sempre `NULL` (exibidas como `—`), jamais substituídas por `0`, e ordenadas sempre por último (`NULLS LAST`).
7. **Invariante de Preservação de Stablecoins (`FR-021`)**: `rd_asset_snapshot` e todas as consultas das 11 visões jamais filtram `is_stablecoin = true` por padrão.
