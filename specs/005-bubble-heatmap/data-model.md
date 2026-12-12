# Phase 1 — Modelo de Dados: Bubble (`005-bubble-heatmap`)

**Módulo Spring Modulith**: `com.cryptostocks.bubble`  
**Bloco Exclusivo Flyway**: `V050`–`V059` (zero colisão com `shared` `V001`–`V009` e demais módulos `V010`–`V079`)  
**Prefixo Exclusivo de Tabelas**: `bb_*`  
**Banco de Dados**: PostgreSQL 18 + TimescaleDB `2.31.2` (`ddl-auto=validate`, `open-in-view=false`)  
**Precisão Financeira & Temporal (Princípio II — NON-NEGOTIABLE)**: ZERO `DOUBLE PRECISION`/`REAL`; 100% `NUMERIC(20,8)` (preços), `NUMERIC(28,8)` (market cap, volume, deltas absolutos), `NUMERIC(10,4)` (percentuais e pesos visuais) e `TIMESTAMPTZ` armazenado em **UTC** (`DATE`/`TIME` para calendários civis de pregão).

---

## 1. Visão Geral das Entidades e Fronteira de Titularidade (`owner_id` / Gate G3)

Todas as tabelas do módulo `bubble` (`bb_*`) representam **dados globais de mercado e calendário bursátil compartilhados** (sem registros privados de usuário na Fase 1), não contendo dados pessoais sujeitos a isolamento por usuário nem risco de IDOR/BOLA:
- A visão configurada do mapa (`market`, `timeframe`, `metric`, `rankRange`) é estado efêmero de sessão/URL da interface (`FR-002`), sem tabela proprietária.
- Preferências globais persistidas do usuário pertencem ao módulo `platform`/`shared` (isoladas por `owner_id` + `FORCE ROW LEVEL SECURITY` via `OwnerContextPort`).
- Caso versões futuras adicionem entidades pessoais no módulo `bubble` (faixa reservada `V055`–`V059` ou sub-versões `V059_1__...`, ex.: presets salvos do usuário), elas **DEVERÃO** incluir `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` com `ENABLE/FORCE ROW LEVEL SECURITY` seguindo o contrato canônico da Constituição.
- Nenhuma tabela `bb_*` possui `FOREIGN KEY` nem `JOIN` SQL apontando para tabelas de `radar` (`rd_*`), `stocks` (`st_*`) ou `shared` (`sh_*`), garantindo isolamento estrito de banco por módulo (Princípio I / Gate G1).
- **Zero Duplicação de Calendário EUA (`st_us_market_holiday`)**: A tabela `bb_market_calendar_holiday` (`V053`) armazena **exclusivamente feriados e regras de pregão da B3** (`CHECK (market = 'B3')`). Feriados oficiais NYSE/Nasdaq, *early closes* e status da sessão de ações americanas (`US_STOCKS`) são consumidos estritamente de `004-stocks-inteligencia` via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` — **ZERO duplicação de linhas de feriados dos EUA em `bb_*`**.

---

## 2. Plano de Migrações Flyway (`V050`–`V059` + Sub-Versionamento Pós-Faixa)

| Versão | Arquivo SQL | Responsabilidade |
|---|---|---|
| `V050` | `V050__bubble_create_b3_instrument.sql` | Cria `bb_b3_instrument` (registro canônico do universo Top 100 ações líquidas da B3) e índices de liquidez/ativo. |
| `V051` | `V051__bubble_create_b3_quote_snapshot_hypertable.sql` | Cria `bb_b3_quote_snapshot`, converte em **hipertabela TimescaleDB** (`chunk_time_interval => INTERVAL '7 days'`), habilita compressão colunar após 14 dias e política de retenção automática de **60 dias**. |
| `V052` | `V052__bubble_create_bubble_snapshot.sql` | Cria `bb_bubble_snapshot` (projeção materializada a cada 30 min para `CRYPTO`, `US_STOCKS` e `B3`) com restrições de integridade e índices de leitura por `(market, rank_position)` e `(market, symbol)`. |
| `V053` | `V053__bubble_create_market_calendar_holiday.sql` | Cria `bb_market_calendar_holiday` restrita **exclusivamente à B3** (`CHECK (market = 'B3')`) com feriados nacionais oficiais B3 (2026–2028), abertura tardia da Quarta-Feira de Cinzas (`13:00 BRT`) e janela estendida de inverno B3 (`17:55 BRT`). **ZERO linhas NYSE/Nasdaq** (consumidas de `004` via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`). |
| `V054` | `V054__bubble_create_refresh_run.sql` | Cria `bb_refresh_run` (auditoria operacional e metadados de frescor/degradação por mercado a cada ciclo de 30 min). |
| `V055`–`V059` | *(5 slots livres reservados)* | Evolução futura exclusiva do módulo `bubble` dentro do bloco primário. |
| `V059_1__...`+ | *(Sub-versões Flyway pós-faixa)* | Evolução após o esgotamento de `V050`–`V059` (`V059_1__...`, `V059_2__...`), sem jamais invadir a faixa de outro módulo. |

> **Política Oficial de Sub-Versionamento Flyway Pós-Faixa**: O módulo `bubble` possui o bloco primário exclusivo `V050`–`V059` (atualmente `V050`–`V054` utilizados, restando **5 slots livres** em `V055`–`V059`). Uma vez esgotado o bloco primário `V050`–`V059`, todas as migrações futuras do módulo **DEVEM** utilizar sub-versões Flyway (`V059_1__<descricao>.sql`, `V059_2__<descricao>.sql`, ...) e **NUNCA** cruzar para a faixa de versões de outro módulo (`V001`–`V049`, `V060`–`V079`).

---

## 3. Especificação Detalhada das Tabelas (`bb_*`)

### 3.1 `bb_b3_instrument` (`V050`)
Catálogo das Top 100 ações mais líquidas da B3 mantido pelo módulo `bubble` (cruzando `brapi.dev /api/quote/list` com a composição oficial `IBXX`/`IBOV` da B3).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `symbol` | `VARCHAR(16)` | `PRIMARY KEY`, `CHECK (symbol ~ '^[A-Z0-9]{4,12}$')` | Ticker canônico na B3 (ex.: `PETR4`, `VALE3`, `ITUB4`, `BPAC11`). |
| `yahoo_symbol` | `VARCHAR(24)` | `NOT NULL UNIQUE` | Ticker equivalente para backfill histórico Yahoo (ex.: `PETR4.SA`). |
| `name` | `VARCHAR(160)` | `NOT NULL` | Nome completo/empresarial sanitizado do ativo (ex.: `Petróleo Brasileiro S.A. - Petrobras`). |
| `sector` | `VARCHAR(80)` | `NULL` | Setor econômico na B3 (informativo). |
| `logo_url` | `VARCHAR(512)` | `NULL`, `CHECK (logo_url IS NULL OR logo_url LIKE 'https://%')` | URL sanitizada `https://` validada contra allowlist (nunca `javascript:`/`data:`). |
| `ibrx100_member` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Indica presença confirmada na carteira teórica oficial `IBXX` (IBrX-100). |
| `ibov_member` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Indica presença confirmada na carteira teórica oficial `IBOV`. |
| `liquidity_rank` | `SMALLINT` | `NOT NULL`, `CHECK (liquidity_rank BETWEEN 1 AND 200)` | Posição de liquidez/volume na última sincronização diária. |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Indica se o ativo integra o universo ativo Top 100 B3. |
| `last_universe_sync_at` | `TIMESTAMPTZ` | `NOT NULL` | Última sincronização da composição do universo (UTC). |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Carimbo de criação (UTC). |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Carimbo de atualização (UTC). |

**Índices**:
- `idx_bb_b3_instrument_active_rank` em `(active, liquidity_rank) WHERE active = TRUE`

---

### 3.2 `bb_b3_quote_snapshot` (`V051` — Hipertabela TimescaleDB)
Série temporal de cotações B3 em intervalos de **30 minutos** durante o pregão regular (e pontos diários de fechamento de backfill `1mo`), fonte determinística para cálculo dos deltas `1h`, `24h`, `1w` e `1m` de preço e capitalização de mercado.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `symbol` | `VARCHAR(16)` | `NOT NULL`, `REFERENCES bb_b3_instrument(symbol)` | Ticker B3 (chave estrangeira interna ao módulo `bubble`). |
| `captured_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante exato da captura/referência em UTC (coluna de particionamento TimescaleDB). |
| `snapshot_kind` | `VARCHAR(20)` | `NOT NULL`, `CHECK (snapshot_kind IN ('INTRADAY_30M', 'SESSION_OPEN', 'SESSION_CLOSE', 'DAILY_BACKFILL'))` | Classificação do ponto temporal para seleções exatas de janela `1h` vs. fechamentos `24h`/`1w`/`1m`. |
| `price_brl` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (price_brl > 0)` | Preço unitário exato em `BRL`. |
| `market_cap_brl` | `NUMERIC(28,8)` | `NULL`, `CHECK (market_cap_brl IS NULL OR market_cap_brl >= 0)` | Capitalização de mercado total em `BRL` (nulável quando indisponível em ponto histórico de backfill). |
| `volume_brl` | `NUMERIC(28,8)` | `NULL`, `CHECK (volume_brl IS NULL OR volume_brl >= 0)` | Volume financeiro negociado em `BRL`. |
| `reported_change_24h_pct` | `NUMERIC(10,4)` | `NULL` | Variação diária oficial (`%`) reportada pela fonte na coleta. |
| `source_provider` | `VARCHAR(32)` | `NOT NULL`, `CHECK (source_provider IN ('BRAPI_LIST', 'YAHOO_SA_BACKFILL', 'YAHOO_SA_FALLBACK'))` | Provedor gratuito que originou o snapshot. |

**Chave Primária e Configuração TimescaleDB**:
- `PRIMARY KEY (symbol, captured_at)` (obrigatório incluir coluna temporal na PK da hipertabela; **nenhuma tabela** referencia `bb_b3_quote_snapshot` por FK, respeitando restrição do TimescaleDB).
- `SELECT create_hypertable('bb_b3_quote_snapshot', 'captured_at', chunk_time_interval => INTERVAL '7 days');`
- Compressão colunar: `timescaledb.compress`, `timescaledb.compress_segmentby = 'symbol'`, `timescaledb.compress_orderby = 'captured_at DESC'`, política `add_compression_policy(..., INTERVAL '14 days')`.
- Retenção: `add_retention_policy('bb_b3_quote_snapshot', INTERVAL '60 days')` (cobre janela `1m` de 30 dias com folga de 2×).

**Índices**:
- `idx_bb_b3_quote_kind_time` em `(symbol, snapshot_kind, captured_at DESC)` — acelera busca do fechamento de referência de `1w` e `1m` e do snapshot `1h` intradiário.

---

### 3.3 `bb_bubble_snapshot` (`V052` — Projeção Materializada 30 min)
Projeção de leitura materializada e atômica por mercado (`CRYPTO` Top 250, `US_STOCKS` Top 200, `B3` Top 100), atualizada a cada 30 minutos a partir de `CryptoMarketDataPort` (`002`), `UsStocksMarketDataPort` (`004`) e `bb_b3_quote_snapshot` (`005`). Garante leituras p95 < 150ms, zero chamadas externas durante requisições REST e degradação graciosa (*stale-while-revalidate*).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador interno da linha da projeção. |
| `market` | `VARCHAR(16)` | `NOT NULL`, `CHECK (market IN ('CRYPTO', 'US_STOCKS', 'B3'))` | Mercado financeiro do ativo. |
| `symbol` | `VARCHAR(24)` | `NOT NULL` | Ticker/símbolo canônico (ex.: `BTC`, `KAITO`, `AAPL`, `BRK.B`, `PETR4`). |
| `name` | `VARCHAR(160)` | `NOT NULL` | Nome completo do ativo. |
| `rank_position` | `INTEGER` | `NOT NULL`, `CHECK (rank_position >= 1 AND rank_position <= 300)` | Posição no ranking por capitalização de mercado decrescente dentro do mercado (`1..250` Crypto, `1..200` US, `1..100` B3). |
| `currency` | `CHAR(3)` | `NOT NULL`, `CHECK ((market IN ('CRYPTO', 'US_STOCKS') AND currency = 'USD') OR (market = 'B3' AND currency = 'BRL'))` | Moeda padrão invariante por mercado (`FR-016`). |
| `unit_price` | `NUMERIC(20,8)` | `NOT NULL`, `CHECK (unit_price >= 0)` | Preço unitário atual na moeda do mercado (suporta micro-caps até 8 casas). |
| `market_cap` | `NUMERIC(28,8)` | `NOT NULL`, `CHECK (market_cap >= 0)` | Capitalização de mercado total na moeda do mercado. |
| `pct_1h` | `NUMERIC(10,4)` | `NULL` | Variação percentual de preço em `1h` (para `US_STOCKS`/`B3`, valor real do pregão atual ou `NULL` antes do primeiro tick; o domínio zera em `0.0000` fora de `OPEN`). |
| `pct_24h` | `NUMERIC(10,4)` | `NOT NULL` | Variação percentual de preço em `24h/1d`. |
| `pct_1w` | `NUMERIC(10,4)` | `NULL` | Variação percentual de preço em `1w` (nulável apenas para ativos recém-listados sem 7 dias de histórico). |
| `pct_1m` | `NUMERIC(10,4)` | `NULL` | Variação percentual de preço em `1m`. |
| `mcap_delta_1h` | `NUMERIC(28,8)` | `NULL` | Variação absoluta da capitalização de mercado em `1h` na moeda do mercado (`NULL` = temporariamente indisponível). |
| `mcap_delta_24h` | `NUMERIC(28,8)` | `NULL` | Variação absoluta da capitalização de mercado em `24h/1d`. |
| `mcap_delta_1w` | `NUMERIC(28,8)` | `NULL` | Variação absoluta da capitalização de mercado em `1w`. |
| `mcap_delta_1m` | `NUMERIC(28,8)` | `NULL` | Variação absoluta da capitalização de mercado em `1m`. |
| `reference_close_at` | `TIMESTAMPTZ` | `NULL` | Data/hora UTC do último pregão regular encerrado de referência (`US_STOCKS`/`B3`; `NULL` para `CRYPTO`). |
| `captured_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC da coleta efetiva dos dados deste ativo. |
| `source_module` | `VARCHAR(24)` | `NOT NULL`, `CHECK (source_module IN ('RADAR_002', 'STOCKS_004', 'BUBBLE_B3_005'))` | Origem auditável comprovando zero duplicação externa. |
| `source_stale` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Marca se o registro veio de cache/fallback degradado. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC da última materialização. |

**Restrições de Unicidade e Índices**:
- `uq_bb_bubble_snapshot_market_symbol` (`UNIQUE (market, symbol)`)
- `uq_bb_bubble_snapshot_market_rank` (`UNIQUE (market, rank_position)`) — atualizada atomicamente em transação por mercado (substituição em lote na mesma transação `@Transactional` impedindo leituras parciais).
- `idx_bb_bubble_snapshot_market_rank_range` em `(market, rank_position ASC)` — cobre consulta de faixa `BETWEEN :startRank AND :endRank` via *index-only/range scan*.

---

### 3.4 `bb_market_calendar_holiday` (`V053` — Exclusivamente B3)
Calendário oficial de pregões, feriados nacionais, aberturas tardias, fechamentos antecipados e janelas estendidas **exclusivamente para a B3** (`America/Sao_Paulo`).

> **Proibição de Duplicação de Feriados EUA (`st_us_market_holiday`)**: Esta tabela **NUNCA** armazena linhas de `US_STOCKS` (NYSE/Nasdaq), sendo protegida em banco pela restrição `CHECK (market = 'B3')`. Feriados oficiais NYSE/Nasdaq, *early closes* (`13:00 ET`) e status da sessão de ações americanas residem exclusivamente em `st_us_market_holiday` (`004-stocks-inteligencia`) e são consumidos estritamente via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador da regra de calendário B3. |
| `market` | `VARCHAR(16)` | `NOT NULL DEFAULT 'B3'`, `CHECK (market = 'B3')` | Restringe estritamente o armazenamento à bolsa brasileira (`B3`), impedindo duplicação de `st_us_market_holiday` (`004`). |
| `calendar_date` | `DATE` | `NOT NULL` | Data civil no fuso oficial da B3 (`America/Sao_Paulo`). |
| `entry_type` | `VARCHAR(24)` | `NOT NULL`, `CHECK (entry_type IN ('FULL_HOLIDAY', 'EARLY_CLOSE', 'LATE_OPEN', 'EXTENDED_CLOSE'))` | Tipo de exceção ao horário regular padrão da B3. |
| `session_open_local` | `TIME` | `NULL` | Horário local de abertura na B3 quando não for feriado integral (ex.: `13:00:00` na Quarta-Feira de Cinzas; `10:00:00` na janela estendida de inverno). |
| `session_close_local` | `TIME` | `NULL` | Horário local de fechamento na B3 quando houver override (ex.: `17:55:00` no horário estendido de inverno B3). |
| `holiday_name_pt` | `VARCHAR(120)` | `NOT NULL` | Descrição amigável em PT-BR para exibição no selo contextual de sessão B3 (ex.: `Dia da Consciência Negra (Brasil)`, `Carnaval (B3)`, `Quarta-Feira de Cinzas (B3)`). |

**Restrições e Índices**:
- `chk_bb_calendar_market_b3_only` (`CHECK (market = 'B3')`) — garante em nível de DDL zero duplicação de feriados NYSE/Nasdaq.
- `uq_bb_calendar_market_date` (`UNIQUE (market, calendar_date)`)
- `CHECK ((entry_type = 'FULL_HOLIDAY' AND session_open_local IS NULL AND session_close_local IS NULL) OR (entry_type <> 'FULL_HOLIDAY' AND session_open_local IS NOT NULL AND session_close_local IS NOT NULL AND session_open_local < session_close_local))`
- **Fontes Autoritativas de Sessão por Mercado (Zero Duplicação)**:
  - `CRYPTO`: `ZoneId.of("UTC")`, `CONTINUOUS_24_7` (sem feriados).
  - `B3`: `ZoneId.of("America/Sao_Paulo")`, avaliado por `MarketSessionEvaluator` exclusivamente sobre `bb_market_calendar_holiday` (`CHECK (market = 'B3')`), seg–sex `10:00`–`17:00` (e `10:00`–`17:55` quando `America/New_York` estiver fora do DST — i.e., `EST`, UTC-5 — ou sobrescrito por `EXTENDED_CLOSE`/`LATE_OPEN`/`EARLY_CLOSE` em `bb_market_calendar_holiday`).
  - `US_STOCKS`: **ZERO linhas em `bb_market_calendar_holiday`**. Feriados NYSE/Nasdaq (`st_us_market_holiday`), *early closes* (`13:00 ET`) e estado de sessão (`OPEN`, `PRE_MARKET`, `AFTER_HOURS`, `CLOSED`) são consumidos estritamente de `004-stocks-inteligencia` via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` (normalizando `AFTER_HOURS` → `CLOSED` para o pregão regular do Bubble).

---

### 3.5 `bb_refresh_run` (`V054`)
Registro leve de saúde e frescor das execuções de materialização de 30 minutos por mercado, alimentando `freshness` (`asOf`, `nextRefreshAt`, `stale`, `dataStatus`) em `/map`, `/assets/{market}/{symbol}` e `/sessions`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador da execução. |
| `market` | `VARCHAR(16)` | `NOT NULL`, `CHECK (market IN ('CRYPTO', 'US_STOCKS', 'B3'))` | Mercado processado. |
| `started_at` | `TIMESTAMPTZ` | `NOT NULL` | Início UTC do ciclo. |
| `finished_at` | `TIMESTAMPTZ` | `NULL` | Término UTC do ciclo. |
| `status` | `VARCHAR(24)` | `NOT NULL`, `CHECK (status IN ('RUNNING', 'SUCCEEDED', 'DEGRADED_STALE', 'FAILED'))` | Resultado operacional da atualização. |
| `assets_count` | `INTEGER` | `NOT NULL DEFAULT 0`, `CHECK (assets_count >= 0)` | Quantidade real de ativos materializados. |
| `source_provider` | `VARCHAR(40)` | `NOT NULL` | Provedor ou módulo fonte (`RADAR_002`, `STOCKS_004`, `BRAPI_LIST`, `YAHOO_SA_FALLBACK`). |
| `failure_code` | `VARCHAR(64)` | `NULL` | Código técnico sanitizado em caso de falha (nunca stack trace ou URL com chave). |

**Índices**:
- `idx_bb_refresh_run_market_finished` em `(market, finished_at DESC)`

---

## 4. Diagrama de Entidades e Relacionamentos Internos (`bubble`)

```mermaid
erDiagram
    bb_b3_instrument ||--o{ bb_b3_quote_snapshot : "possui snapshots 30m (hypertable)"
    bb_b3_instrument {
        varchar symbol PK
        varchar yahoo_symbol UK
        varchar name
        smallint liquidity_rank
        boolean ibrx100_member
        boolean active
        timestamptz last_universe_sync_at
    }
    bb_b3_quote_snapshot {
        varchar symbol PK,FK
        timestamptz captured_at PK
        varchar snapshot_kind
        numeric price_brl
        numeric market_cap_brl
        numeric volume_brl
        numeric reported_change_24h_pct
        varchar source_provider
    }
    bb_bubble_snapshot {
        uuid id PK
        varchar market
        varchar symbol
        integer rank_position
        char currency
        numeric unit_price
        numeric market_cap
        numeric pct_1h
        numeric pct_24h
        numeric pct_1w
        numeric pct_1m
        numeric mcap_delta_1h
        numeric mcap_delta_24h
        numeric mcap_delta_1w
        numeric mcap_delta_1m
        timestamptz reference_close_at
        timestamptz captured_at
        boolean source_stale
    }
    bb_market_calendar_holiday {
        uuid id PK
        varchar market
        date calendar_date
        varchar entry_type
        time session_open_local
        time session_close_local
        varchar holiday_name_pt
    }
    bb_refresh_run {
        uuid id PK
        varchar market
        timestamptz started_at
        timestamptz finished_at
        varchar status
        integer assets_count
        varchar source_provider
    }
```

---

## 5. Máquina de Estados da Sessão de Mercado (`MarketSessionStatus`)

```mermaid
stateDiagram-v2
    [*] --> CONTINUOUS_24_7 : market == CRYPTO
    CONTINUOUS_24_7 --> CONTINUOUS_24_7 : 24/7 UTC (1h sempre ativo)

    [*] --> CLOSED : US_STOCKS ou B3 (fim de semana, feriado ou pos-fechamento)
    [*] --> PRE_MARKET : US_STOCKS ou B3 (dia util antes da abertura regular)
    [*] --> OPEN : US_STOCKS ou B3 (dentro do pregao regular)

    CLOSED --> PRE_MARKET : 00:00 fuso local de dia util com pregao (1h permanece 0,0%)
    PRE_MARKET --> OPEN : Abertura regular (09:30 ET / 10:00 BRT) + 1o tick valido libera 1h
    OPEN --> CLOSED : Fechamento regular (16:00 ET / 17:00 ou 17:55 BRT / early close) -> zera 1h e grava referenceCloseAt
    CLOSED --> CLOSED : Fim de semana ou feriado assimetrico EUA/Brasil (1h=0,0%; 24h/1w/1m no ultimo fechamento)
```

### Regras de Validação e Invariantes de Domínio
1. **Faixas de Ranking e Auto-Clamping (`FR-005`, `FR-013`)**:
   - Universos máximos: `CRYPTO = 250` (`1-100`, `101-200`, `201-300` exibindo até 50 ativos reais `Top 201–250`), `US_STOCKS = 200` (`1-100`, `101-200`), `B3 = 100` (`1-100`).
   - Se a faixa solicitada iniciar acima do total de ativos disponíveis no mercado de destino (`rangeStart > totalAvailableAssets`), o serviço reajusta automaticamente para `1-100`, devolvendo `rankRangeClamped = true`, `requestedRankRange`, `appliedRankRange = "1-100"` e preservando `timeframe` e `metric`.
   - Nunca são geradas bolhas vazias ou fictícias para completar 100 itens.
2. **Invariante de Moeda por Mercado (`FR-016`)**:
   - `CRYPTO` e `US_STOCKS` sempre `USD`; `B3` sempre `BRL` — validado no domínio e reforçado por `CHECK` constraint em `bb_bubble_snapshot`.
3. **Invariante de Janela `1h` Zerada (`FR-010`, `FR-011`, `FR-012`)**:
   - Para `market IN (US_STOCKS, B3)` — com sessão `US_STOCKS` obtida estritamente de `004` via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` e sessão `B3` avaliada sobre `bb_market_calendar_holiday` (`CHECK (market = 'B3')`) — se `session.status != OPEN` **OU** `snapshot.capturedAt < currentSessionOpenUtc`, então `pct_1h` exposto = `0.0000`, `mcap_delta_1h` exposto = `0.00000000`, `zeroedBySession = true`, `direction = NEUTRAL`.
4. **Invariante de Aviso Não-Consultivo (`FR-018`, Gate G8)**:
   - Toda projeção de mapa e todo detalhe de ativo inclui explicitamente metadado informativo não-consultivo e jamais expõe rótulos imperativos de compra/venda.
