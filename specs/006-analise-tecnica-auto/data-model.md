# Modelo de Dados e Plano de Migrações Flyway (`V060`–`V069`): Análise Técnica Diária Automatizada (`006-analise-tecnica-auto`)

**Módulo Spring Modulith**: `com.cryptostocks.technicalanalysis`  
**Banco de Dados**: PostgreSQL 18 (+ TimescaleDB 2.31.2 na instância compartilhada)  
**Bloco Flyway Exclusivo**: `V060`–`V069`  
**Prefixo de Tabelas Exclusivo**: `ta_*`  
**Classificação de Titularidade (`G3`)**: Modelo global de leitura compartilhada de mercado (sem dados pessoais de carteira/usuário; filtros por aba são mantidos por sessão no frontend).

---

## 1. Visão Geral das Entidades e Relacionamentos

```mermaid
erDiagram
    ta_daily_batch ||--o{ ta_asset_analysis : "contem (batch_id, market)"
    ta_asset_analysis ||--o{ ta_key_region : "possui (analysis_id)"

    ta_daily_batch {
        uuid id PK
        varchar market
        date analysis_date
        date source_ohlcv_close_date
        varchar status
        int expected_universe_count
        int analyzed_count
        timestamptz started_at
        timestamptz published_at
        timestamptz superseded_at
        varchar failure_reason
    }

    ta_asset_analysis {
        uuid id PK
        uuid batch_id FK
        varchar market
        int universe_rank
        varchar ticker
        varchar asset_name
        numeric reference_price
        numeric sma_20
        numeric sma_50
        varchar sentiment
        text sentiment_rationale
        varchar pattern_code
        varchar pattern_label
        numeric pattern_probability
        varchar pattern_stage
        text stage_rationale
        jsonb chart_geometry
        text commentary_text
        varchar commentary_source
        timestamptz commentary_generated_at
        date analysis_date
        timestamptz created_at
    }

    ta_key_region {
        uuid id PK
        uuid analysis_id FK
        varchar region_type
        numeric price_level
        varchar label
        varchar contextual_role
        smallint touch_count
        numeric strength_score
        smallint display_order
    }
```

> **Isolamento Modular (`Princípio I` / `G1`)**: `ta_asset_analysis` identifica naturalmente cada ativo pelo par `(batch_id, ticker)`, armazenando o `ticker` / símbolo canônico (`BTC`, `ETH`, `NVDA`, `TSM`) recebido via API pública de `002 radar` (`CryptoMarketDataPort`, chaveado por `String symbol`) ou `004 stocks` (`UsStocksMarketDataPort`, chaveado por `String ticker`), **SEM chave estrangeira SQL nem `JOIN` cruzando fronteiras de módulo** para `sh_assets`, `rd_*` ou `st_*`. O par `(batch_id, market)` possui chave estrangeira composta interna para `ta_daily_batch(id, market)`, garantindo em nível de banco que um lote `CRYPTO` jamais contenha ativos `US_STOCKS` e vice-versa (`FR-001`).

---

## 2. Especificação Detalhada das Tabelas (`ta_*`)

### 2.1 `ta_daily_batch` (Lote Diário de Análise)

Controla o ciclo de vida atômico de cada execução diária iniciada às 07:00 BRT por mercado.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único do lote |
| `market` | `VARCHAR(16)` | `NOT NULL CHECK (market IN ('CRYPTO', 'US_STOCKS'))` | Mercado alvo do lote |
| `analysis_date` | `DATE` | `NOT NULL` | Data civil BRT (`America/Sao_Paulo`) exibida na coluna `Data da Análise` |
| `source_ohlcv_close_date` | `DATE` | `NOT NULL` | Data do fechamento diário OHLCV mais recente consumido (previne sobrescrita sem novo pregão) |
| `status` | `VARCHAR(16)` | `NOT NULL CHECK (status IN ('PROCESSING', 'PUBLISHED', 'SUPERSEDED', 'FAILED'))` | Estado da máquina de publicação atômica |
| `expected_universe_count` | `INTEGER` | `NOT NULL CHECK (expected_universe_count > 0)` | Universo esperado (`250` para Cripto, `200` para EUA) |
| `analyzed_count` | `INTEGER` | `NOT NULL DEFAULT 0 CHECK (analyzed_count >= 0)` | Total de ativos efetivamente analisados no lote |
| `started_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de início da execução |
| `published_at` | `TIMESTAMPTZ` | `NULL` | Instante UTC em que o lote foi promovido a `PUBLISHED` |
| `superseded_at` | `TIMESTAMPTZ` | `NULL` | Instante UTC em que o lote foi substituído por um lote mais novo |
| `failure_reason` | `VARCHAR(500)` | `NULL` | Motivo resumido sanitizado apenas quando `status = 'FAILED'` |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Controle de concorrência otimista (`@Version`) |

**Restrições e Índices Críticos**:
- `UNIQUE (id, market)` — habilita a FK composta `(batch_id, market)` em `ta_asset_analysis` impedindo mistura de mercados (`FR-001`).
- **Índice Único Parcial de Publicação Atômica**:
  - `CREATE UNIQUE INDEX uq_ta_daily_batch_one_published_per_market ON ta_daily_batch (market) WHERE status = 'PUBLISHED';`
  - Garante no motor PostgreSQL que existe **no máximo 1 lote `PUBLISHED` ativo por mercado** em qualquer instante (`FR-003`).
- **Índice Único Parcial Anti-Execução Duplicada**:
  - `CREATE UNIQUE INDEX uq_ta_daily_batch_single_processing_per_market ON ta_daily_batch (market) WHERE status = 'PROCESSING';`
  - Impede dois schedulers concorrentes de gerarem lotes simultâneos para o mesmo mercado.
- **Invariantes de Estado (`CHECK`)**:
  - `(status <> 'PUBLISHED') OR (published_at IS NOT NULL AND analyzed_count > 0)`
  - `(status <> 'SUPERSEDED') OR (superseded_at IS NOT NULL)`
  - `(status <> 'FAILED') OR (failure_reason IS NOT NULL)`
- Índice de retenção: `idx_ta_daily_batch_cleanup ON ta_daily_batch (status, published_at)`.

---

### 2.2 `ta_asset_analysis` (Análise Técnica de Ativo)

Armazena a leitura técnica determinística de cada ativo dentro de um `ta_daily_batch`, sua geometria gráfica em JSONB e o cache diário do comentário técnico em PT-BR.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único da análise (usado em `/analyses/{analysisId}`) |
| `batch_id` | `UUID` | `NOT NULL` | Referência ao lote proprietário |
| `market` | `VARCHAR(16)` | `NOT NULL CHECK (market IN ('CRYPTO', 'US_STOCKS'))` | Mercado do ativo (`TechnicalAnalysisMarket`, FK composta com `batch_id`) |
| `universe_rank` | `INTEGER` | `NOT NULL CHECK (universe_rank > 0)` | Posição no ranking Top 250 / Top 200 (ordenação padrão da tabela) |
| `ticker` | `VARCHAR(24)` | `NOT NULL` | Símbolo/ticker (ex.: `BTC`, `ETH`, `NVDA`, `TSM`) |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome do ativo (ex.: `Bitcoin`, `Nvidia Corporation`) |
| `reference_price` | `NUMERIC(20,8)` | `NOT NULL CHECK (reference_price > 0)` | Preço de fechamento de referência em `USD` (ZERO `double`/`float`) |
| `sma_20` | `NUMERIC(20,8)` | `NULL CHECK (sma_20 IS NULL OR sma_20 > 0)` | Média móvel simples de 20 períodos em `USD` |
| `sma_50` | `NUMERIC(20,8)` | `NULL CHECK (sma_50 IS NULL OR sma_50 > 0)` | Média móvel simples de 50 períodos em `USD` |
| `sentiment` | `VARCHAR(16)` | `NOT NULL CHECK (sentiment IN ('BULLISH', 'NEUTRO', 'BEARISH'))` | Classificação de sentimento |
| `sentiment_rationale` | `TEXT` | `NOT NULL CHECK (char_length(trim(sentiment_rationale)) > 0)` | Texto determinístico em PT-BR exibido no tooltip de `Sentimento` (`FR-006`) |
| `pattern_code` | `VARCHAR(32)` | `NOT NULL CHECK (pattern_code IN ('NENHUM','CANAL_DE_ALTA','CANAL_DE_BAIXA','FUNDO_DUPLO','TOPO_DUPLO','TRIANGULO_ASCENDENTE','TRIANGULO_DESCENDENTE','TRIANGULO_SIMETRICO','OCO','OCOI','BANDEIRA_DE_ALTA','BANDEIRA_DE_BAIXA'))` | Código canônico do padrão gráfico detectado ou `NENHUM` |
| `pattern_label` | `VARCHAR(64)` | `NOT NULL` | Rótulo de exibição PT-BR (ex.: `Nenhum`, `Canal de Alta`, `Fundo Duplo`) |
| `pattern_probability` | `NUMERIC(10,4)` | `NULL` | Probabilidade percentual (`55.0000`–`92.0000`) quando há padrão; obrigatoriamente `NULL` quando `NENHUM` |
| `pattern_stage` | `VARCHAR(16)` | `NULL CHECK (pattern_stage IS NULL OR pattern_stage IN ('EMERGENTE','ROMPIMENTO','RETESTE','HISTORICO'))` | Estágio do padrão quando detectado; `NULL` quando `NENHUM` |
| `stage_rationale` | `TEXT` | `NULL` | Texto explicativo em PT-BR exibido no tooltip de `Estágio do Padrão` (`FR-007`); `NULL` quando `NENHUM` |
| `chart_geometry` | `JSONB` | `NOT NULL DEFAULT '{"schemaVersion":1,"pattern":null,"markers":[]}'::jsonb` | Geometria estruturada do padrão e marcadores de rompimento/reteste para overlay no Lightweight Charts 5.3 |
| `commentary_text` | `TEXT` | `NULL` | Comentário técnico escrito em PT-BR (gerado sob demanda em `Ver análise` e mantido em cache durante o lote) |
| `commentary_source` | `VARCHAR(32)` | `NULL CHECK (commentary_source IS NULL OR commentary_source IN ('AI_GEMINI','AI_OLLAMA','DETERMINISTIC_FALLBACK'))` | Origem do comentário armazenado em cache |
| `commentary_generated_at` | `TIMESTAMPTZ` | `NULL` | Instante UTC da geração do comentário |
| `analysis_date` | `DATE` | `NOT NULL` | Data civil BRT do lote (desnormalizada para leitura direta e invariante de tabela) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de gravação |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Controle otimista para gravação concorrente do cache de comentário |

**Restrições de Integridade Críticas (`FR-005` / `SC-004`)**:
- **FK Composta Anti-Mistura de Mercado**:
  - `FOREIGN KEY (batch_id, market) REFERENCES ta_daily_batch (id, market) ON DELETE CASCADE`
- **Unicidade Natural por Lote**:
  - `UNIQUE (batch_id, ticker)` (chave natural alinhada a `String symbol` de `002 radar` e `String ticker` de `004 stocks`)
- **Invariante Estrita de `Padrão Gráfico = Nenhum` (`CHECK`)**:
  ```sql
  CONSTRAINT chk_ta_pattern_consistency CHECK (
      (pattern_code = 'NENHUM'
          AND pattern_label = 'Nenhum'
          AND pattern_probability IS NULL
          AND pattern_stage IS NULL
          AND stage_rationale IS NULL
          AND (chart_geometry->'pattern' IS NULL OR chart_geometry->'pattern' = 'null'::jsonb))
      OR
      (pattern_code <> 'NENHUM'
          AND pattern_probability IS NOT NULL
          AND pattern_probability >= 55.0000
          AND pattern_probability <= 92.0000
          AND pattern_stage IS NOT NULL
          AND stage_rationale IS NOT NULL
          AND char_length(trim(stage_rationale)) > 0
          AND chart_geometry->'pattern' IS NOT NULL
          AND chart_geometry->'pattern' <> 'null'::jsonb)
  )
  ```
- **Invariante de Cache de Comentário (`CHECK`)**:
  ```sql
  CONSTRAINT chk_ta_commentary_consistency CHECK (
      (commentary_text IS NULL AND commentary_source IS NULL AND commentary_generated_at IS NULL)
      OR
      (commentary_text IS NOT NULL AND commentary_source IS NOT NULL AND commentary_generated_at IS NOT NULL)
  )
  ```
- **Índices de Filtragem Multicoluna e Busca (`FR-008`–`FR-010`, `SC-003`)**:
  - `idx_ta_analysis_batch_filters ON ta_asset_analysis (batch_id, market, sentiment, pattern_code, pattern_stage)`
  - `idx_ta_analysis_batch_rank ON ta_asset_analysis (batch_id, universe_rank ASC)`
  - `idx_ta_analysis_batch_prob ON ta_asset_analysis (batch_id, pattern_probability DESC NULLS LAST)`
  - `idx_ta_analysis_ticker_lower ON ta_asset_analysis (batch_id, LOWER(ticker) text_pattern_ops)`
  - `idx_ta_analysis_name_lower ON ta_asset_analysis (batch_id, LOWER(asset_name) text_pattern_ops)`

---

### 2.3 `ta_key_region` (`Regiões Importantes`)

Armazena os níveis numéricos exatos de suporte e resistência exibidos tanto como linhas horizontais no gráfico anotado (painel esquerdo) quanto na lista `Regiões Importantes` (painel direito).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
| --- | --- | --- | --- |
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único da região |
| `analysis_id` | `UUID` | `NOT NULL REFERENCES ta_asset_analysis(id) ON DELETE CASCADE` | Análise proprietária |
| `region_type` | `VARCHAR(16)` | `NOT NULL CHECK (region_type IN ('SUPORTE', 'RESISTENCIA'))` | Classificação do nível |
| `price_level` | `NUMERIC(20,8)` | `NOT NULL CHECK (price_level > 0)` | Preço exato da região em `USD` (ZERO `double`/`float`) |
| `label` | `VARCHAR(64)` | `NOT NULL` | Rótulo curto para gráfico e painel (ex.: `Suporte 1`, `Resistência 2`, `Linha de Pescoço`) |
| `contextual_role` | `VARCHAR(160)` | `NULL` | Papel técnico opcional (ex.: `Antiga resistência convertida em suporte`) |
| `touch_count` | `SMALLINT` | `NOT NULL DEFAULT 1 CHECK (touch_count >= 1)` | Quantidade de toques de pivôs confirmando o nível |
| `strength_score` | `NUMERIC(10,4)` | `NOT NULL CHECK (strength_score >= 0 AND strength_score <= 100)` | Força relativa determinística do nível (`0`–`100`) |
| `display_order` | `SMALLINT` | `NOT NULL CHECK (display_order >= 1)` | Ordem determinística de exibição no painel `Regiões Importantes` |

**Índices**:
- `UNIQUE (analysis_id, display_order)`
- `idx_ta_key_region_analysis ON ta_key_region (analysis_id, region_type, price_level DESC)`

---

## 3. Esquema JSONB de `ta_asset_analysis.chart_geometry`

Todos os valores de preço dentro do JSONB são serializados como **strings decimais exatas** (sem notação científica e sem float JSON) e datas em formato ISO-8601 `YYYY-MM-DD`, garantindo precisão `BigDecimal` ponta a ponta.

```json
{
  "schemaVersion": 1,
  "pattern": {
    "code": "CANAL_DE_ALTA",
    "label": "Canal de Alta",
    "stage": "RETESTE",
    "lines": [
      {
        "role": "UPPER_TRENDLINE",
        "style": "SOLID",
        "startDate": "2026-09-10",
        "startPrice": "84500.00000000",
        "endDate": "2026-11-25",
        "endPrice": "96200.00000000"
      },
      {
        "role": "LOWER_TRENDLINE",
        "style": "SOLID",
        "startDate": "2026-09-12",
        "startPrice": "78200.00000000",
        "endDate": "2026-11-25",
        "endPrice": "89900.00000000"
      }
    ],
    "pivots": [
      { "date": "2026-09-12", "price": "78200.00000000", "kind": "SWING_LOW" },
      { "date": "2026-10-08", "price": "91400.00000000", "kind": "SWING_HIGH" },
      { "date": "2026-10-29", "price": "85100.00000000", "kind": "SWING_LOW" },
      { "date": "2026-11-18", "price": "95300.00000000", "kind": "SWING_HIGH" }
    ],
    "fillPolygon": true
  },
  "markers": [
    {
      "date": "2026-11-20",
      "price": "95300.00000000",
      "type": "BREAKOUT",
      "label": "Rompimento"
    },
    {
      "date": "2026-11-24",
      "price": "95150.00000000",
      "type": "RETEST",
      "label": "Reteste"
    }
  ]
}
```

- Quando `pattern_code = 'NENHUM'`, o campo `pattern` é obrigatoriamente `null` e `markers` é `[]` (`FR-015`).

---

## 4. Máquina de Estados da Publicação Atômica do Lote Diário

```mermaid
stateDiagram-v2
    [*] --> PROCESSING : Scheduler 07:00 BRT inicia lote (lock por market)
    PROCESSING --> FAILED : Erro ou cobertura insuficiente (<90%)\n(Lote PUBLISHED anterior permanece intacto)
    PROCESSING --> PUBLISHED : Transacao ACID unica:\n1) PUBLISHED anterior -> SUPERSEDED\n2) PROCESSING -> PUBLISHED\n3) afterCommit evict cache + evento
    PUBLISHED --> SUPERSEDED : Promocao atomica do proximo lote valido
    SUPERSEDED --> [*] : Retencao/limpeza apos 7 dias
    FAILED --> [*] : Retencao/limpeza apos 7 dias
```

**Garantias Transacionais**:
1. **Zero visibilidade parcial**: consultas de leitura filtram sempre `b.status = 'PUBLISHED'`.
2. **Troca instantânea**: `SUPERSEDED` + `PUBLISHED` acontecem na mesma transação SQL curta, sob o índice único parcial `uq_ta_daily_batch_one_published_per_market`.
3. **Preservação em fins de semana/feriados EUA**: para `US_STOCKS`, o scheduler avalia `UsMarketCalendarPort` (que delega a `UsStocksMarketDataPort.getUsMarketSessionStatus(clock.instant()).tradingDay()`) e `latestSourceCloseDate > currentPublished.sourceOhlcvCloseDate` antes de sequer criar um registro `PROCESSING`, mantendo o lote de sexta-feira (ou último dia útil) intocado com sua `analysis_date` real.

---

## 5. Plano de Migrações Flyway (`V060`–`V069`) e Política de Sub-versionamento

| Versão | Arquivo SQL | Responsabilidade |
| --- | --- | --- |
| `V060` | `V060__ta_create_daily_batch.sql` | Cria `ta_daily_batch`, constraints de estado/mercado, `UNIQUE(id, market)` e índices únicos parciais `PUBLISHED`/`PROCESSING` |
| `V061` | `V061__ta_create_asset_analysis.sql` | Cria `ta_asset_analysis`, FK composta `(batch_id, market)`, constraints `chk_ta_pattern_consistency` e `chk_ta_commentary_consistency`, e índices compostos/funcionais de filtro e busca |
| `V062` | `V062__ta_create_key_region.sql` | Cria `ta_key_region` (`NUMERIC(20,8)`), FK para `ta_asset_analysis(id) ON DELETE CASCADE` e índices de ordenação |
| `V063` | `V063__ta_grants_and_retention_indexes.sql` | Concede permissões mínimas DML (`SELECT, INSERT, UPDATE, DELETE`) ao papel de runtime `app_user` (sem DDL) e cria índice auxiliar de limpeza de lotes expirados |
| `V064`–`V069` | *(6 slots livres reservados ao módulo `006`)* | Margem reservada para evoluções futuras do módulo `technicalanalysis` dentro do bloco primário sem colisão com `V050`–`V059` (`bubble`) nem `V070`–`V079` (`platform`) |

> **Política Oficial de Sub-versionamento Flyway Pós-Faixa**: O módulo `006-analise-tecnica-auto` utiliza atualmente `V060`–`V063` (4 migrações ativas, **6 slots livres** em `V064`–`V069`). Caso o bloco primário (`V060`–`V069`) seja futuramente esgotado, todas as migrações subsequentes **DEVEM** utilizar sub-versões Flyway ancoradas no limite superior da própria faixa (**`V069_1__<descricao>.sql`**, **`V069_2__<descricao>.sql`**, ...) e **NUNCA** atravessar para o bloco reservado de outro módulo (`V050`–`V059` ou `V070`–`V079`). O Flyway garante ordenação determinística (`V069 < V069_1 < V069_2 < V070`).

---

## 6. Estratégia de Cache L1 (Caffeine via Spring Cache, Pronto para Redis)

| Cache Name (`@Cacheable`) | Chave | TTL | Tamanho Máx. | Invalidação |
| --- | --- | --- | --- | --- |
| `ta-latest-batch` | `market` (`CRYPTO`, `US_STOCKS`, `ALL`) | `10 min` | `10` | Evict imediato em `afterCommit` da troca atômica do lote |
| `ta-analyses-facets` | `batchId` | `30 min` | `10` | Evict imediato na publicação de novo lote |
| `ta-analysis-detail` | `analysisId` | `15 min` | `500` | Evict pontual quando `POST .../commentary` grava novo comentário em cache |
| `ta-analysis-chart` | `analysisId` | `15 min` | `300` | Evict na publicação de novo lote |

- Todas as chaves são `String` simples e todos os valores são `record` DTOs serializáveis (`Serializable` / JSON-friendly), prontos para promoção transparente para **Redis** ao ativar o perfil `redis` (`Princípio II` / `G2`).
