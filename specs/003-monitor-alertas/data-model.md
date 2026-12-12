# Modelo de Dados e Regras de Persistência (Fase 1): Radar Monitor e Alertas Personalizados

**Feature**: `003-monitor-alertas` | **Módulo**: `com.cryptostocks.monitor`  
**Alocação Flyway Exclusiva**: `V030`–`V039` (`V030`–`V035` usados, 4 slots livres `V036`–`V039`; pós-faixa via sub-versões `V039_1__...`, `V039_2__...`) | **Prefixo de Tabelas Exclusivo**: `mn_*`  
**SGBD**: PostgreSQL 18 + TimescaleDB 2.31.2 | **Precisão**: `NUMERIC(20,8)` / `NUMERIC(28,8)` / `NUMERIC(10,4)` (ZERO `DOUBLE PRECISION` / `REAL`)

---

## 1. Visão Geral das Entidades e Fronteira Modular

O módulo `monitor` é proprietário exclusivo das tabelas prefixadas com `mn_*`. Em estrita conformidade com o **Princípio I (Gate G1)** da Constituição, **não existem chaves estrangeiras (FKs) nem `JOIN`s SQL** apontando para tabelas de outros módulos (`sh_*`, `rd_*`, `pf_*`, `pl_*`). Identificadores de ativos (`asset_symbol`, `asset_name`, `market_cap_rank`, `is_stablecoin`) são obtidos via contrato público `RadarSnapshotQueryPort` (`002 radar`) e materializados localmente nas projeções `mn_alert_event` e `mn_active_alert_state`.

```mermaid
erDiagram
    mn_preset_filter ||--o{ mn_active_alert_state : "preset_filter_id (PRESET)"
    mn_custom_alert ||--o{ mn_active_alert_state : "custom_alert_id (CUSTOM, CASCADE)"
    mn_preset_filter ||--o{ mn_alert_event : "filter_id (lógico, PRESET)"
    mn_custom_alert ||--o{ mn_alert_event : "filter_id (lógico, CUSTOM)"
    mn_evaluation_cycle_checkpoint ||--o{ mn_alert_event : "cycle_id (lógico)"
    mn_monitor_preference {
        uuid owner_id PK
        varchar active_mode
        uuid_array selected_filter_ids
        boolean sound_alert_enabled
        bigint version
        timestamptz updated_at
    }
    mn_idempotency_record {
        uuid owner_id PK
        varchar idempotency_key PK
        varchar operation
        char request_hash
        smallint response_status
        jsonb response_body_json
        timestamptz created_at
        timestamptz expires_at
    }
```

---

## 2. Plano de Migrações Flyway (`V030`–`V039`)

Todas as migrações seguem `ddl-auto=validate` e são executadas pelo papel privilegiado `migrator`, enquanto a aplicação opera com o papel não-superusuário `app_user` (`NOBYPASSRLS`):

| Versão | Arquivo | Escopo |
| --- | --- | --- |
| **`V030`** | `V030__monitor_schema_core.sql` | Criação de `mn_preset_filter` e `mn_custom_alert` com colunas JSONB tipadas, constraints de integridade e índices B-Tree + GIN. |
| **`V031`** | `V031__monitor_seed_presets.sql` | Carga idempotente (`ON CONFLICT (slug) DO NOTHING`) dos **13 presets curados** (`Day Trade 1h`, `Swing Trade 4h`, `Position Trade Diário/Semanal`) com descrições, cuidados de risco não-consultivos e regras JSONB. |
| **`V032`** | `V032__monitor_alert_event_hypertable.sql` | Criação da hipertabela TimescaleDB `mn_alert_event` (`chunk_time_interval = 7 dias`), índices temporais, compressão automática após 7 dias e política de retenção de 30 dias (`>= 24h` garantido). |
| **`V033`** | `V033__monitor_active_state_and_cycle_log.sql` | Criação de `mn_active_alert_state` (`Business`) e `mn_evaluation_cycle_checkpoint` (controle de idempotência do ciclo de 5 min). |
| **`V034`** | `V034__monitor_preferences_and_idempotency.sql` | Criação de `mn_monitor_preference` (modo, filtros selecionados, som) e `mn_idempotency_record` (anti-duplicação em retentativas). |
| **`V035`** | `V035__monitor_rls_policies.sql` | Ativação de `ENABLE/FORCE ROW LEVEL SECURITY`, políticas `owner_isolation` em tabelas pessoais e mistas, e permissões estritas (`GRANT SELECT` em `mn_preset_filter`) para `app_user`. |
| **`V036`–`V039`** | *(Reservado — 4 slots livres)* | Bloco primário reservado para evoluções futuras do módulo `monitor` sem colisão com `004 stocks` (`V040`–`V049`). |
| **`V039_1`+** | `V039_1__...`, `V039_2__...` *(Política pós-faixa)* | **Política oficial de sub-versionamento Flyway**: após o esgotamento do bloco primário `V030`–`V039`, todas as migrações futuras do módulo `monitor` **DEVEM** utilizar sub-versões Flyway (`V039_1__...`, `V039_2__...`) e **nunca** cruzar para a faixa alocada de outro módulo (`V040+`). |

---

## 3. Especificação Detalhada das Tabelas (`mn_*`)

### 3.1 `mn_preset_filter` — Catálogo Curado de Filtros Pré-definidos (Global, Somente Leitura em Runtime)

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador estável do preset (UUID fixo determinístico no seed `V031`). |
| `slug` | `VARCHAR(64)` | `NOT NULL UNIQUE` | Identificador legível único (ex.: `bullish-supremo`, `possivel-fundo`). |
| `name` | `VARCHAR(80)` | `NOT NULL` | Nome exibido na aba **Pré-definidos**. |
| `operational_profile` | `VARCHAR(32)` | `NOT NULL CHECK (IN ('DAY_TRADE_1H', 'SWING_TRADE_4H', 'POSITION_TRADE_DAILY_WEEKLY'))` | Perfil operacional de agrupamento na interface (`FR-007`). |
| `icon` | `VARCHAR(32)` | `NOT NULL` | Token fechado do catálogo `AlertIcon` (ex.: `FLAME`, `TRENDING_UP`, `SHIELD_ALERT`). |
| `color` | `VARCHAR(32)` | `NOT NULL` | Token fechado da paleta `AlertColor` (ex.: `EMERALD`, `ROSE`, `AMBER`, `SKY`). |
| `short_summary` | `VARCHAR(200)` | `NOT NULL` | Resumo curto para lista de filtros (sem exigir carga do endpoint de detalhes). |
| `description` | `TEXT` | `NOT NULL` | Explicação completa servida isoladamente via `GET /api/v1/monitor/filters/{id}/details`. |
| `risk_notes` | `TEXT` | `NOT NULL` | Pontos de atenção de risco (ex.: esticamento em sobrecompra) com postura informativa. |
| `conditions_json` | `JSONB` | `NOT NULL CHECK (jsonb_typeof(conditions_json) = 'array' AND jsonb_array_length(conditions_json) BETWEEN 1 AND 10)` | Lista ordenada de condições `RuleCondition` avaliadas em lógica **E (AND)**. |
| `display_order` | `SMALLINT` | `NOT NULL` | Ordem canônica de exibição dentro do perfil operacional. |
| `active` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Permite desativar presets obsoletos preservando referências históricas. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC da última atualização. |

- **Índices**: `idx_mn_preset_profile_order (operational_profile, display_order) WHERE active = TRUE`, `idx_mn_preset_conditions_gin USING GIN (conditions_json jsonb_path_ops)`.
- **Segurança**: `app_user` recebe apenas `GRANT SELECT`; alertas customizados jamais escrevem nesta tabela (`Edge Case #5`).

### 3.2 `mn_custom_alert` — Alertas Customizados do Usuário (`owner_id` + RLS)

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único do alerta customizado. |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Fronteira de titularidade (`OwnerContextPort`, pronta para Fase 2 JWT/OAuth2 + RLS). |
| `name` | `VARCHAR(80)` | `NOT NULL CHECK (char_length(btrim(name)) BETWEEN 3 AND 80)` | Nome sanitizado em texto puro (OWASP HTML Sanitizer). |
| `icon` | `VARCHAR(32)` | `NOT NULL` | Token fechado validado contra enum `AlertIcon`. |
| `color` | `VARCHAR(32)` | `NOT NULL` | Token fechado validado contra enum `AlertColor`. |
| `description` | `VARCHAR(500)` | `NULL CHECK (description IS NULL OR char_length(description) <= 500)` | Descrição opcional sanitizada em texto puro. |
| `conditions_json` | `JSONB` | `NOT NULL CHECK (jsonb_typeof(conditions_json) = 'array' AND jsonb_array_length(conditions_json) BETWEEN 1 AND 10)` | Regras combinadas em lógica **E (AND)**, livres de contradição lógica. |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Controle de concorrência otimista (`@Version`). |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de criação. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC da última edição. |

- **Índices**: `idx_mn_custom_alert_owner_updated (owner_id, updated_at DESC)`, `idx_mn_custom_alert_conditions_gin USING GIN (conditions_json jsonb_path_ops)`.
- **Regra de colisão de nomes (`Edge Case #5`)**: Não há unicidade contra `mn_preset_filter.name`; o usuário pode dar o mesmo nome de um preset sem qualquer interferência, pois a aba `Customizados` lê exclusivamente `mn_custom_alert`.
- **Quota defensiva de domínio**: máximo de `50` alertas customizados ativos por `owner_id` (validado em `ManageCustomAlertService`).

### 3.3 `mn_alert_event` — Hipertabela TimescaleDB do Feed `Real Time`

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `NOT NULL DEFAULT gen_random_uuid()` | Identificador do evento (compõe PK com `triggered_at`). |
| `triggered_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC exato do disparo (coluna de particionamento TimescaleDB). |
| `cycle_id` | `UUID` | `NOT NULL` | ID do ciclo de 5 min (`RadarCycleCompletedEvent.cycleId`) ou UUID de reavaliação imediata de alerta customizado. |
| `filter_origin` | `VARCHAR(16)` | `NOT NULL CHECK (IN ('PRESET', 'CUSTOM'))` | Origem do filtro acionado. |
| `filter_id` | `UUID` | `NOT NULL` | Referência lógica ao `id` de `mn_preset_filter` ou `mn_custom_alert` (sem FK para suportar compressão TimescaleDB sem travas). |
| `owner_id` | `UUID` | `NULL` | `NULL` quando `PRESET`; `NOT NULL` igual ao `owner_id` do alerta quando `CUSTOM`. |
| `asset_symbol` | `VARCHAR(24)` | `NOT NULL` | Símbolo canônico do criptoativo (ex.: `BTC`, `ETH`, `USDT`, `PEPE`). |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome do ativo no instante do disparo. |
| `market_cap_rank` | `INTEGER` | `NULL CHECK (market_cap_rank IS NULL OR market_cap_rank > 0)` | Posição de capitalização de mercado (`Rank`) no instante do disparo. |
| `is_stablecoin` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Flag preservada (`USDT`, `USDC`, `PYUSD`, etc.) para exibição normal de sinal *risk-off* (`FR-015`). |
| `trigger_price_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (trigger_price_usd > 0)` | Cotação unitária exata em USD no disparo (suporta tokens `< $1,00` com até 8 casas decimais). |
| `filter_name_snapshot` | `VARCHAR(80)` | `NOT NULL` | Snapshot do nome do filtro no disparo. |
| `filter_icon_snapshot` | `VARCHAR(32)` | `NOT NULL` | Snapshot do ícone do filtro no disparo. |
| `filter_color_snapshot` | `VARCHAR(32)` | `NOT NULL` | Snapshot da cor do filtro no disparo. |
| `matched_metrics_json` | `JSONB` | `NOT NULL` | Valores decimais/categóricos exatos que dispararam cada condição (números serializados como string decimal plena, nunca notação científica). |

- **Constraints**:
  - `PRIMARY KEY (triggered_at, id)`
  - `CONSTRAINT uq_mn_alert_event_idempotent UNIQUE (triggered_at, filter_id, asset_symbol, cycle_id)`
  - `CONSTRAINT ck_mn_alert_event_owner_scope CHECK ((filter_origin = 'PRESET' AND owner_id IS NULL) OR (filter_origin = 'CUSTOM' AND owner_id IS NOT NULL))`
- **TimescaleDB**:
  - `create_hypertable('mn_alert_event', by_range('triggered_at', INTERVAL '7 days'), if_not_exists => TRUE)`
  - Compressão colunar após `7 dias` (`timescaledb.compress_segmentby = 'filter_id'`, `timescaledb.compress_orderby = 'triggered_at DESC'`)
  - Política de retenção automática: `add_retention_policy('mn_alert_event', INTERVAL '30 days')` (superando amplamente o mínimo de `24h`).
- **Índices**: `idx_mn_event_filter_time (filter_id, triggered_at DESC)`, `idx_mn_event_owner_time (owner_id, triggered_at DESC) WHERE owner_id IS NOT NULL`, `idx_mn_event_symbol_time (asset_symbol, triggered_at DESC)`.

### 3.4 `mn_active_alert_state` — Estado Ativo Persistente do Feed `Business`

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador interno do estado ativo. |
| `filter_origin` | `VARCHAR(16)` | `NOT NULL CHECK (IN ('PRESET', 'CUSTOM'))` | Origem do filtro. |
| `preset_filter_id` | `UUID` | `NULL REFERENCES mn_preset_filter(id) ON DELETE CASCADE` | FK preenchida apenas quando `filter_origin = 'PRESET'`. |
| `custom_alert_id` | `UUID` | `NULL REFERENCES mn_custom_alert(id) ON DELETE CASCADE` | FK preenchida apenas quando `filter_origin = 'CUSTOM'` (exclusão em cascata ao remover alerta). |
| `filter_id` | `UUID` | `NOT NULL GENERATED ALWAYS AS (COALESCE(preset_filter_id, custom_alert_id)) STORED` | Chave unificada indexada para consulta rápida por `selectedFilterIds`. |
| `owner_id` | `UUID` | `NULL` | `NULL` quando `PRESET`; obrigatório quando `CUSTOM`. |
| `asset_symbol` | `VARCHAR(24)` | `NOT NULL` | Símbolo do criptoativo. |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome atualizado do criptoativo. |
| `market_cap_rank` | `INTEGER` | `NULL CHECK (market_cap_rank IS NULL OR market_cap_rank > 0)` | `Rank` atual de capitalização. |
| `is_stablecoin` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Preserva identificação de stablecoin no modo `Business`. |
| `trigger_price_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (trigger_price_usd > 0)` | Preço em USD quando o ativo entrou no estado ativo. |
| `current_price_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (current_price_usd > 0)` | Preço em USD no último ciclo verificado. |
| `activated_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC em que a condição tornou-se verdadeira. |
| `last_verified_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC do último ciclo de 5 min que confirmou o estado ativo. |
| `matched_metrics_json` | `JSONB` | `NOT NULL` | Leituras técnicas correntes das condições satisfeitas. |

- **Constraints**:
  - `CONSTRAINT uq_mn_active_state_filter_asset UNIQUE (filter_id, asset_symbol)`
  - `CONSTRAINT ck_mn_active_state_origin_fk CHECK ((filter_origin = 'PRESET' AND preset_filter_id IS NOT NULL AND custom_alert_id IS NULL AND owner_id IS NULL) OR (filter_origin = 'CUSTOM' AND custom_alert_id IS NOT NULL AND preset_filter_id IS NULL AND owner_id IS NOT NULL))`
- **Índices**: `idx_mn_active_filter_activated (filter_id, activated_at DESC)`, `idx_mn_active_owner (owner_id, filter_id) WHERE owner_id IS NOT NULL`, `idx_mn_active_rank (filter_id, market_cap_rank ASC NULLS LAST)`.

### 3.5 `mn_monitor_preference` — Preferências Ativas do Monitor (`owner_id` + RLS)

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `owner_id` | `UUID` | `PRIMARY KEY DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular das preferências (1 registro por titular). |
| `active_mode` | `VARCHAR(16)` | `NOT NULL DEFAULT 'REAL_TIME' CHECK (IN ('REAL_TIME', 'BUSINESS'))` | Modo de visualização persistido (`FR-001`, `FR-005`, `FR-018`). |
| `selected_filter_ids` | `UUID[]` | `NOT NULL DEFAULT '{}'` | Lista ordenada de IDs de filtros ativos (presets e/ou customizados); máx. `30` filtros simultâneos. |
| `sound_alert_enabled` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Alerta sonoro opcional no navegador — **desligado por padrão** (`Clarificação 3`, `FR-004`). |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Controle otimista (`@Version`). |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC da última alteração. |

- **Nota de moeda**: a moeda preferencial (`USD` padrão, `BRL`, `EUR`) NÃO é duplicada aqui; é lida da fonte única de verdade `CurrencyPreferencePort` (`shared`/`007 platform`), assegurando consistência transversal em toda a plataforma (`FR-016`, `SC-006`).

### 3.6 `mn_idempotency_record` — Proteção Contra Duplicação em Retentativas (`owner_id` + RLS)

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular da operação. |
| `idempotency_key` | `VARCHAR(64)` | `NOT NULL` | Chave UUID v4 enviada pelo cliente no cabeçalho `Idempotency-Key`. |
| `operation` | `VARCHAR(32)` | `NOT NULL CHECK (IN ('CREATE_CUSTOM_ALERT', 'UPDATE_CUSTOM_ALERT'))` | Operação protegida. |
| `request_hash` | `CHAR(64)` | `NOT NULL` | Hash SHA-256 canônico do payload sanitizado (detecta reuso indevido com payload diferente → `409`). |
| `response_status` | `SMALLINT` | `NOT NULL` | Código HTTP original (`201` ou `200`). |
| `response_body_json` | `JSONB` | `NOT NULL` | Resposta serializada devolvida integralmente em retentativas válidas. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de registro. |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | Expiração (`created_at + 24h`) para limpeza periódica. |

- **PK & Índice**: `PRIMARY KEY (owner_id, idempotency_key)`, `idx_mn_idempotency_expires (expires_at)`.

### 3.7 `mn_evaluation_cycle_checkpoint` — Idempotência do Ciclo de 5 Minutos

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `cycle_id` | `UUID` | `PRIMARY KEY` | Identificador único vindo de `RadarCycleCompletedEvent.cycleId`. |
| `radar_evaluated_at` | `TIMESTAMPTZ` | `NOT NULL` | Timestamp UTC da conclusão do cálculo no módulo `radar`. |
| `processed_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Timestamp UTC de conclusão da avaliação no `monitor`. |
| `evaluated_asset_count` | `INTEGER` | `NOT NULL CHECK (evaluated_asset_count >= 0)` | Quantidade de ativos Top 250 avaliados. |
| `events_emitted_count` | `INTEGER` | `NOT NULL CHECK (events_emitted_count >= 0)` | Novos eventos inseridos em `mn_alert_event`. |
| `active_states_count` | `INTEGER` | `NOT NULL CHECK (active_states_count >= 0)` | Total de estados ativos resultantes em `mn_active_alert_state`. |
| `stale` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Indica se o ciclo utilizou snapshot em degradação graciosa (*stale-while-revalidate*). |

---

## 4. Esquema JSONB Tipado de `RuleCondition` e Matriz de Validação/Contradição

Cada elemento do array `conditions_json` é desserializado por **Jackson 3** em uma `sealed interface RuleCondition` discriminada por `indicator`, rejeitando qualquer propriedade desconhecida (`FAIL_ON_UNKNOWN_PROPERTIES`) e serializando decimais com `WRITE_BIGDECIMAL_AS_PLAIN`:

| `indicator` | `timeframe` Permitido (Alinhado a `002`) | `parameter` / `horizon` Permitido | `operator` Permitido | Valor Alvo (`targetValue` / `targetStates`) | Mapeamento 1-para-1 em `RadarAssetSnapshotView` (`002`) | Regra de Contradição em Lógica E (`AND`) |
| --- | --- | --- | --- | --- | --- | --- |
| **`TREND`** | `1h` (`SHORT_TERM`); `4h` (`SHORT_TERM`, `MEDIUM_TERM`); `1d` (`SHORT_TERM`, `MEDIUM_TERM`, `LONG_TERM`); `1w` (`LONG_TERM`) | `SHORT_TERM`, `MEDIUM_TERM`, `LONG_TERM` | `EQ`, `NEQ`, `IN` | Subconjunto de `{BAIXA_FORTE, BAIXA, NEUTRA, ALTA, ALTA_FORTE}` | `(1h, SHORT_TERM) → trend1h`; `(4h/1d, SHORT_TERM) → trendShortTerm`; `(4h/1d, MEDIUM_TERM) → trendMediumTerm`; `(1d/1w, LONG_TERM) → trendLongTerm` | Interseção vazia de `EnumSet` para o mesmo campo canônico resolvido (`trend1h`, `trendShortTerm`, `trendMediumTerm`, `trendLongTerm`). |
| **`TREND_TRANSITION`** | `1h` (`SHORT_TERM`); `4h` (`SHORT_TERM`, `MEDIUM_TERM`); `1d` (`SHORT_TERM`, `MEDIUM_TERM`, `LONG_TERM`); `1w` (`LONG_TERM`) | `SHORT_TERM`, `MEDIUM_TERM`, `LONG_TERM` | `EQ`, `IN` | `{BAIXA_FORTE_TO_BAIXA, BAIXA_TO_NEUTRA, NEUTRA_TO_ALTA, ALTA_TO_ALTA_FORTE, ALTA_FORTE_TO_ALTA, ALTA_TO_NEUTRA, NEUTRA_TO_BAIXA, BAIXA_TO_BAIXA_FORTE, STABLE_BAIXA_FORTE, STABLE_BAIXA, STABLE_NEUTRA, STABLE_ALTA, STABLE_ALTA_FORTE, UNCHANGED}` | `(1h, SHORT_TERM) → trend1hTransition`; `(4h/1d, SHORT_TERM) → trendShortTransition`; `(4h/1d, MEDIUM_TERM) → trendMediumTransition`; `(1d/1w, LONG_TERM) → trendLongTransition` | Interseção vazia de `EnumSet` para o mesmo campo de transição resolvido. |
| **`RSI`** | `1h`, `4h`, `1d`, `1w` | `VALUE`, `MOVING_AVERAGE` | Numérico (`GT`, `GTE`, `LT`, `LTE`, `EQ`) ou Categórico (`EQ` zona) | Decimal `[0.0000, 100.0000]` OU `{OVERSOLD (<30), NEUTRAL ([30,70]), OVERBOUGHT (>70)}` | `VALUE → rsi1h / rsi4h / rsi1d / rsi1w` (+ `rsi*Zone`); `MOVING_AVERAGE → rsiMa1h / rsiMa4h / rsiMa1d / rsiMa1w` | Interseção vazia de intervalos `BigDecimal` (após normalizar zonas em intervalos) para o mesmo `(RSI, timeframe, parameter)`. |
| **`STOCHASTIC`** | **`1d` (fixo)** | `FAST`, `SLOW` | Numérico (`GT`, `GTE`, `LT`, `LTE`, `EQ`) ou Categórico (`EQ` zona) | Decimal `[0.0000, 100.0000]` OU `{OVERSOLD (<20), NEUTRAL ([20,80]), OVERBOUGHT (>80)}` | `(1d, FAST) → stochFastValue` / `stochFastStatus`; `(1d, SLOW) → stochSlowValue` / `stochSlowStatus` | Interseção vazia de intervalos `BigDecimal` para o mesmo `(STOCHASTIC, 1d, parameter)`. |
| **`MOVING_AVERAGE_CROSS`** | **`EMA_12_X_EMA_50`**: `1h`, `4h`, `1d` · **`EMA_9_X_*` / `SMA_9_X_*`**: **`1d` (fixo)** | `EMA_12_X_EMA_50`, `EMA_9_X_12`, `EMA_9_X_26`, `EMA_9_X_50`, `EMA_9_X_100`, `SMA_9_X_12`, `SMA_9_X_26`, `SMA_9_X_50`, `SMA_9_X_100` | `EQ` | `{ABOVE, BELOW}` *(disparo `Real Time` via transição `AlertTransitionReconciler`)* | `EMA_12_X_EMA_50 → ema12Vs501h / ema12Vs504h / ema12Vs501d`; `EMA_9_X_* → ema9Vs12/26/50/100`; `SMA_9_X_* → sma9Vs12/26/50/100` | `ABOVE` incompatível com `BELOW` no mesmo `(timeframe, parameter)`. |
| **`MARKET_CAP`** | **`null` (proibido informar)** | `USD` | `GT`, `GTE`, `LT`, `LTE`, `EQ` | Decimal `>= 0` (`NUMERIC(28,8)`, em USD) | `marketCapUsd` | Interseção vazia de intervalos `BigDecimal` para `(MARKET_CAP, USD)` (ex.: `> 1B` E `< 500M`). |
| **`ATTENTION_VOLUME`** | **`1d` (fixo)** | `DIRECTION` | `EQ`, `IN` | `{POSITIVE, NEGATIVE, ANY}` (sempre exige `\|variação diária\| >= 2× média 10d`) | `attentionVolumeTriggered` (`true`) + `attentionVolumeDirection` | `POSITIVE` ∩ `NEGATIVE` = `∅` bloqueado. |
| **`PRICE_MOVEMENT`** | `1h`, `4h`, `1d`, `1w` | `PERCENT_CHANGE` | `GT`, `GTE`, `LT`, `LTE`, `EQ` | Decimal `[-100.0000, 10000.0000]` (%) | `1h → priceChange1hPct`; `4h → priceChange4hPct`; `1d → perf1d`; `1w → perf1w` | Interseção vazia de intervalos `BigDecimal` para `(PRICE_MOVEMENT, timeframe)`. |

> **Garantia de zero regras "órfãs" (`InsufficientData` permanente)**: Toda combinação `(indicator, timeframe, parameter)` aceita pelo `BuilderSchemaResponse` e validada na camada `domain` possui correspondência direta 1-para-1 em um campo efetivamente calculado em `RadarAssetSnapshotView` (`002-radar-cripto`); `InsufficientData` ocorre exclusivamente quando um ativo recém-listado ainda não possui histórico suficiente (`null` / `—`).

---

## 5. Catálogo Canônico dos 13 Presets Curados (`V031`)

| Perfil | Slug | Nome | Condições Determinísticas (Lógica `AND`) |
| --- | --- | --- | --- |
| `DAY_TRADE_1H` | `golden-cross-1h` | Golden Cross 1h | `MOVING_AVERAGE_CROSS(1h, EMA_12_X_EMA_50, EQ, ABOVE)` *(disparo Real Time na virada `BELOW → ABOVE`)* |
| `DAY_TRADE_1H` | `death-cross-1h` | Death Cross 1h | `MOVING_AVERAGE_CROSS(1h, EMA_12_X_EMA_50, EQ, BELOW)` *(disparo Real Time na virada `ABOVE → BELOW`)* |
| `DAY_TRADE_1H` | `mudanca-tendencia-alta-1h` | Mudança de Tendência Alta 1h | `TREND_TRANSITION(1h, SHORT_TERM, IN, [NEUTRA_TO_ALTA, ALTA_TO_ALTA_FORTE])` |
| `DAY_TRADE_1H` | `mudanca-tendencia-baixa-1h` | Mudança de Tendência Baixa 1h | `TREND_TRANSITION(1h, SHORT_TERM, IN, [NEUTRA_TO_BAIXA, BAIXA_TO_BAIXA_FORTE])` |
| `DAY_TRADE_1H` | `queda-1h` | Queda de 1h | `PRICE_MOVEMENT(1h, PERCENT_CHANGE, LTE, -3.0000)` |
| `SWING_TRADE_4H` | `hora-de-acompanhar` | Hora de Acompanhar | `MOVING_AVERAGE_CROSS(4h, EMA_12_X_EMA_50, EQ, ABOVE)` **AND** `RSI(4h, VALUE, EQ, OVERBOUGHT)` (`> 70`) |
| `SWING_TRADE_4H` | `alta-explosiva` | Alta Explosiva | `MOVING_AVERAGE_CROSS(4h, EMA_12_X_EMA_50, EQ, ABOVE)` **AND** `TREND_TRANSITION(4h, SHORT_TERM, EQ, ALTA_TO_ALTA_FORTE)` |
| `SWING_TRADE_4H` | `possivel-oportunidade-reentrada` | Possível Oportunidade de Reentrada | `TREND(1d, MEDIUM_TERM, IN, [ALTA, ALTA_FORTE])` **AND** `RSI(4h, VALUE, LT, 30.0000)` |
| `SWING_TRADE_4H` | `bullish-supremo` | Bullish Supremo | `TREND(4h, SHORT_TERM, EQ, ALTA_FORTE)` **AND** `TREND(1d, MEDIUM_TERM, IN, [ALTA, ALTA_FORTE])` **AND** `MOVING_AVERAGE_CROSS(4h, EMA_12_X_EMA_50, EQ, ABOVE)` **AND** `MOVING_AVERAGE_CROSS(1d, EMA_12_X_EMA_50, EQ, ABOVE)` **AND** `RSI(4h, VALUE, GTE, 55.0000)` |
| `SWING_TRADE_4H` | `movimento-bullish` | Movimento Bullish | `TREND(4h, SHORT_TERM, IN, [ALTA, ALTA_FORTE])` **AND** `ATTENTION_VOLUME(1d, DIRECTION, EQ, POSITIVE)` **AND** `RSI(4h, VALUE, GTE, 50.0000)` |
| `SWING_TRADE_4H` | `ascensao-preco-4h` | Ascensão de Preço 4h | `PRICE_MOVEMENT(4h, PERCENT_CHANGE, GTE, 5.0000)` **AND** `TREND(4h, SHORT_TERM, IN, [ALTA, ALTA_FORTE])` |
| `POSITION_TRADE_DAILY_WEEKLY` | `possivel-fundo` | Possível Fundo | `RSI(1d, MOVING_AVERAGE, LTE, 32.0000)` **AND** `MARKET_CAP(USD, GT, 1000000000.00000000)` |
| `POSITION_TRADE_DAILY_WEEKLY` | `possivel-fundo-semanal` | Possível Fundo Semanal | `RSI(1w, MOVING_AVERAGE, LTE, 35.0000)` **AND** `MARKET_CAP(USD, GT, 1000000000.00000000)` |

---

## 6. Máquina de Estados: `Business` (Ativo vs. Encerrado) e Emissão `Real Time`

```mermaid
stateDiagram-v2
    [*] --> Inativo
    Inativo --> Ativo: Ciclo 5m ou edição custom\n(ALL AND = true)\n[Insere mn_active_alert_state +\nEmite mn_alert_event]
    Ativo --> Ativo: Novo ciclo 5m\n(ALL AND = true)\n[Atualiza last_verified_at e\ncurrent_price_usd; NÃO duplica Real Time]
    Ativo --> Encerrado: Novo ciclo 5m ou edição custom\n(ANY AND = false ou InsufficientData\nou ativo fora do Top 250)\n[Remove mn_active_alert_state;\nPreserva histórico em mn_alert_event]
    Encerrado --> Ativo: Ciclo futuro\n(ALL AND volta a true)\n[Reinsere mn_active_alert_state +\nEmite novo mn_alert_event]
    Ativo --> RemovidoPorExclusao: Usuário exclui alerta customizado\n[ON DELETE CASCADE em mn_active_alert_state +\nRemove filter_id de mn_monitor_preference]
    RemovidoPorExclusao --> [*]
```

---

## 7. Políticas PostgreSQL Row-Level Security (`V035__monitor_rls_policies.sql`)

Todas as tabelas com dados de usuário habilitam `ENABLE ROW LEVEL SECURITY` e `FORCE ROW LEVEL SECURITY` para o papel `app_user` (`NOBYPASSRLS`), utilizando `SET LOCAL app.current_owner_id` gerenciado transacionalmente pelo `RlsJpaTransactionManager` (`spring.jpa.open-in-view=false`):

| Tabela | Política `SELECT` (`app_user`) | Política `INSERT` / `UPDATE` / `DELETE` (`app_user`) |
| --- | --- | --- |
| `mn_preset_filter` | `GRANT SELECT` global (sem RLS restritivo de leitura; sem permissão de escrita) | **Negado** (`REVOKE INSERT, UPDATE, DELETE`) |
| `mn_custom_alert` | `owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` | Mesmo predicado em `USING` e `WITH CHECK` |
| `mn_monitor_preference` | `owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` | Mesmo predicado em `USING` e `WITH CHECK` |
| `mn_idempotency_record` | `owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` | Mesmo predicado em `USING` e `WITH CHECK` |
| `mn_alert_event` | `filter_origin = 'PRESET' OR owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` | Runtime HTTP: somente `filter_origin = 'CUSTOM' AND owner_id = current_owner_id`. Avaliador de ciclo de presets (`EvaluateMonitorCycleService`): `GRANT monitor_evaluator TO app_user` com troca transacional escopada (`SET LOCAL ROLE monitor_evaluator`) executando inserções `PRESET` com privilégio mínimo restrito a `mn_alert_event`, `mn_active_alert_state` e `mn_evaluation_cycle_checkpoint` (revertido automaticamente no commit/rollback). |
| `mn_active_alert_state` | `filter_origin = 'PRESET' OR owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` | Mesmo isolamento entre runtime HTTP (`CUSTOM` do próprio `owner_id`) e avaliador de ciclo (`SET LOCAL ROLE monitor_evaluator` para `PRESET` + `OwnerContextPort.runAs(OwnerId, Supplier<T>)` para `CUSTOM`). |
