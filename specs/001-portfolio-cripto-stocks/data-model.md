# Modelo de Dados (Phase 1): Portfólio de Criptomoedas e Ações Americanas (Stocks)

**Feature**: `001-portfolio-cripto-stocks`  
**Módulo Spring Modulith**: `com.cryptostocks.portfolio`  
**Bloco Flyway Exclusivo**: `V010` – `V019` *(pós-faixa: sub-versões `V019_1__...`, `V019_2__...`)*  
**Prefixo de Tabelas**: `pf_*`  
**Banco de Dados**: PostgreSQL 18 + TimescaleDB 2.31.2 (`ddl-auto=validate`, `open-in-view=false`)

---

## 1. Diretrizes Estruturais Obrigatórias

1. **Zero Ponto Flutuante Binário**: Nenhuma coluna utiliza `REAL`, `DOUBLE PRECISION` ou `FLOAT`. Preços unitários, quantidades e taxas de câmbio utilizam `NUMERIC(20,8)`; totais financeiros consolidados, aportes e valores de retirada utilizam `NUMERIC(28,8)`; percentuais utilizam `NUMERIC(10,4)`.
2. **Tempo Estrito em UTC**: Todos os instantes de criação/atualização/snapshot/expiração usam `TIMESTAMPTZ` em UTC; datas civis de aporte/retirada e pontos diários de rentabilidade usam `DATE`.
3. **Isolamento de Módulo (Spring Modulith / Princípio I)**: Nenhuma tabela `pf_*` declara chave estrangeira (`FOREIGN KEY`) ou `JOIN` SQL cruzando para tabelas de `shared` (`sh_*`), `radar` (`rd_*`) ou `stocks` (`st_*`). Referências externas a ativos usam `asset_id UUID NOT NULL` validado em aplicação via `com.cryptostocks.shared.port.AssetDirectoryPort` (complementado por `CryptoMarketDataPort` e `StocksQuotePort.searchUsStocks`), acompanhado de snapshot imutável (`asset_symbol`, `asset_name`) para resiliência histórica. Os **favoritos unificados** (`FR-019`, sincronizados com `002-radar`) residem em `sh_user_favorites` (`V006` no núcleo aberto `shared`, com `owner_id` + RLS) e são acessados exclusivamente via `com.cryptostocks.shared.port.FavoritePort` + `FavoriteToggledEvent`, garantindo grafo Spring Modulith 100% acíclico e **7 tabelas exclusivas `pf_*`** (`V010`–`V017`, `V018`–`V019` reservados).
4. **Titularidade (`owner_id`) e Row-Level Security (`FORCE ROW LEVEL SECURITY`)**: **100% das 7 tabelas `pf_*`** (incluindo `pf_idempotency_record`) possuem `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` indexado e política RLS `AS RESTRICTIVE FOR ALL TO app_user` avaliando `owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID`. O runtime da aplicação conecta exclusivamente com a role não-superuser `app_user` (`NOBYPASSRLS`), com contexto transacional via `set_config('app.current_owner_id', ?, true)` em `RlsJpaTransactionManager`.
5. **Idempotência Transacional em Mutações Financeiras**: `POST /api/v1/portfolio/contributions`, `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets` exigem cabeçalho `Idempotency-Key` (UUID) persistido atomicamente em `pf_idempotency_record` (`V017__portfolio_idempotency.sql`) na mesma transação ACID da escrita principal, impedindo duplicação de lotes, retiradas ou carteiras em retentativas de rede e rejeitando reuso com payload divergente (`409 Conflict`, `IDEMPOTENCY_CONFLICT`).
6. **Capacidade Ilimitada e Não-Custodial**: Nenhuma tabela impõe teto quantitativo de ativos, lotes ou carteiras (`FR-024`), e não existe nenhuma tabela ou coluna para chaves de corretora ou sincronização DCA (`Clarification #3`, Gate G8).

---

## 2. Diagrama Entidade-Relacionamento (Escopo `pf_*`)

```mermaid
erDiagram
    pf_wallets {
        UUID id PK
        UUID owner_id
        VARCHAR name
        VARCHAR normalized_name
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    pf_contributions {
        UUID id PK
        UUID owner_id
        UUID asset_id
        VARCHAR asset_class
        VARCHAR asset_symbol
        VARCHAR asset_name
        UUID wallet_id FK "NULL = Sem Carteira"
        DATE operation_date
        VARCHAR input_currency
        NUMERIC fx_rate_to_usd
        NUMERIC input_unit_price
        NUMERIC input_gross_amount
        NUMERIC input_fee_amount
        NUMERIC unit_price_usd
        NUMERIC gross_amount_usd
        NUMERIC fee_amount_usd
        NUMERIC net_invested_usd
        NUMERIC net_quantity
        VARCHAR note
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    pf_withdrawals {
        UUID id PK
        UUID owner_id
        UUID asset_id
        VARCHAR asset_class
        VARCHAR asset_symbol
        VARCHAR asset_name
        UUID wallet_id FK "NULL = Sem Carteira"
        DATE operation_date
        VARCHAR input_currency
        NUMERIC fx_rate_to_usd
        NUMERIC input_unit_price
        NUMERIC input_amount
        NUMERIC unit_price_usd
        NUMERIC amount_usd
        NUMERIC quantity
        VARCHAR note
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    pf_asset_settings {
        UUID id PK
        UUID owner_id
        UUID asset_id
        VARCHAR asset_class
        BOOLEAN hideable
        VARCHAR note
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    pf_view_preferences {
        UUID owner_id PK
        VARCHAR active_asset_class
        BOOLEAN master_privacy_enabled
        UUID_ARRAY selected_wallet_ids
        BOOLEAN include_unassigned_wallet
        BOOLEAN show_closed_positions
        VARCHAR profitability_granularity
        UUID profitability_asset_id
        BOOLEAN profitability_expanded
        TIMESTAMPTZ updated_at
    }

    pf_profitability_snapshots {
        UUID owner_id PK
        VARCHAR asset_class PK
        VARCHAR wallet_scope_key PK
        UUID asset_id PK
        DATE snapshot_date PK
        NUMERIC cost_basis_usd
        NUMERIC market_value_usd
        NUMERIC return_pct
        TIMESTAMPTZ computed_at
    }

    pf_idempotency_record {
        UUID id PK
        UUID owner_id
        UUID idempotency_key
        VARCHAR operation_type
        CHAR request_payload_sha256
        SMALLINT http_status
        JSONB response_body
        TIMESTAMPTZ created_at_utc
        TIMESTAMPTZ expires_at_utc
    }

    pf_wallets ||--o{ pf_contributions : "agrupa (ON DELETE SET NULL)"
    pf_wallets ||--o{ pf_withdrawals : "origina (ON DELETE SET NULL)"
```

---

## 3. Especificação Detalhada das Entidades Persistidas (`pf_*`)

### 3.1 `pf_wallets` (Carteiras Personalizadas — `FR-013`, `FR-015`)
Agrupador nominal compartilhado entre `CRYPTO` e `US_STOCK`. A ausência de vínculo (`wallet_id IS NULL`) nas tabelas de operações representa o agrupamento virtual **`Sem Carteira`**.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador da carteira |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `name` | `VARCHAR(80)` | `NOT NULL CHECK (length(btrim(name)) BETWEEN 1 AND 80)` | Nome sanitizado (texto puro) exibido ao usuário |
| `normalized_name` | `VARCHAR(80)` | `NOT NULL` | `lower(btrim(name))` para unicidade insensível a maiúsculas/espaços |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante de criação (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Última atualização (UTC) |

- **Índices & Unicidade**: `UNIQUE (owner_id, normalized_name)` (bloqueia nomes duplicados no Portfólio — `Edge Case 4`); índice em `(owner_id, created_at)`.
- **Regra de Exclusão Não-Destrutiva**: Antes do `DELETE FROM pf_wallets`, o caso de uso reclassifica em uma mesma transação `pf_contributions.wallet_id = NULL` e `pf_withdrawals.wallet_id = NULL` para aquela carteira e remove o `walletId` das preferências salvas. A FK `ON DELETE SET NULL` atua como salvaguarda adicional no banco.

### 3.2 `pf_contributions` (Lotes de Aporte Manual — `FR-004`, `FR-005`, `FR-008`, `FR-018`)
Armazena cada compra manual com valores originais na moeda ativa no momento do lançamento e valores normalizados em `USD`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador do lote |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `asset_id` | `UUID` | `NOT NULL` | ID canônico do ativo (validado via `AssetDirectoryPort`, sem FK cross-module) |
| `asset_class` | `VARCHAR(16)` | `NOT NULL CHECK (asset_class IN ('CRYPTO', 'US_STOCK'))` | Segregação estrita Cripto vs. Ações EUA |
| `asset_symbol` | `VARCHAR(32)` | `NOT NULL` | Símbolo/ticker canônico (ex.: `BTC`, `AAPL`) |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome descritivo do ativo |
| `wallet_id` | `UUID` | `NULL REFERENCES pf_wallets(id) ON DELETE SET NULL` | Carteira vinculada ou `NULL` (`Sem Carteira`) |
| `operation_date` | `DATE` | `NOT NULL` | Data civil do aporte (atual ou retroativa; validada `<= hoje` na aplicação) |
| `input_currency` | `VARCHAR(3)` | `NOT NULL CHECK (input_currency IN ('USD', 'BRL', 'EUR'))` | Moeda ativa no formulário no ato do lançamento |
| `fx_rate_to_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (fx_rate_to_usd > 0)` | Taxa `1 unidade input_currency -> USD` (`1.00000000` se `USD`) |
| `input_unit_price` | `NUMERIC(20,8)` | `NOT NULL CHECK (input_unit_price > 0)` | Preço unitário informado na moeda de entrada |
| `input_gross_amount` | `NUMERIC(28,8)` | `NOT NULL CHECK (input_gross_amount > 0)` | Valor bruto aportado na moeda de entrada |
| `input_fee_amount` | `NUMERIC(28,8)` | `NOT NULL DEFAULT 0 CHECK (input_fee_amount >= 0 AND input_fee_amount < input_gross_amount)` | Taxa opcional de corretora (`0 <= taxa < valor aportado`) |
| `unit_price_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (unit_price_usd > 0)` | Preço unitário canônico em USD |
| `gross_amount_usd` | `NUMERIC(28,8)` | `NOT NULL CHECK (gross_amount_usd > 0)` | Custo efetivo bruto do lote em USD |
| `fee_amount_usd` | `NUMERIC(28,8)` | `NOT NULL DEFAULT 0 CHECK (fee_amount_usd >= 0 AND fee_amount_usd < gross_amount_usd)` | Taxa convertida em USD |
| `net_invested_usd` | `NUMERIC(28,8)` | `NOT NULL CHECK (net_invested_usd > 0)` | `gross_amount_usd - fee_amount_usd` |
| `net_quantity` | `NUMERIC(20,8)` | `NOT NULL CHECK (net_quantity > 0)` | Quantidade líquida de unidades adquiridas `(input_gross_amount - input_fee_amount) / input_unit_price` |
| `note` | `VARCHAR(1000)` | `NULL` | Anotação livre independente do lote (sanitizada texto puro — `FR-018`) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante de criação (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Última atualização (UTC) |

- **Índices**: `(owner_id, asset_class, asset_id, operation_date, created_at)` para replay cronológico rápido; `(owner_id, wallet_id, asset_class)` para filtros de carteira e exclusão não-destrutiva.
- **Constraints de Domínio Adicionais**:
  - `operation_date <= LocalDate.now(referenceClock)` (bloqueio de data futura — `FR-005`).
  - Edição ou exclusão de lote executa replay completo da posição consolidada e da carteira de origem afetada; qualquer estado intermediário ou final com `saldo_liquido < 0` bloqueia a mutação com `NegativeNetBalanceException` (`FR-008`, `Edge Case 3`).

### 3.3 `pf_withdrawals` (Registros de Retirada / Saque / Venda — `FR-009`, `FR-010`)
Registra vendas/retiradas restritas exclusivamente a ativos detidos na classe ativa e à carteira de origem com saldo (ou `Sem Carteira`).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador da retirada |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `asset_id` | `UUID` | `NOT NULL` | ID canônico do ativo detido |
| `asset_class` | `VARCHAR(16)` | `NOT NULL CHECK (asset_class IN ('CRYPTO', 'US_STOCK'))` | Classe do ativo |
| `asset_symbol` | `VARCHAR(32)` | `NOT NULL` | Símbolo/ticker canônico |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome descritivo do ativo |
| `wallet_id` | `UUID` | `NULL REFERENCES pf_wallets(id) ON DELETE SET NULL` | Carteira de origem ou `NULL` (`Sem Carteira`) |
| `operation_date` | `DATE` | `NOT NULL` | Data civil da retirada (`<= hoje`) |
| `input_currency` | `VARCHAR(3)` | `NOT NULL CHECK (input_currency IN ('USD', 'BRL', 'EUR'))` | Moeda ativa no formulário |
| `fx_rate_to_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (fx_rate_to_usd > 0)` | Taxa `1 unidade input_currency -> USD` |
| `input_unit_price` | `NUMERIC(20,8)` | `NOT NULL CHECK (input_unit_price > 0)` | Preço unitário de venda na moeda de entrada |
| `input_amount` | `NUMERIC(28,8)` | `NOT NULL CHECK (input_amount > 0)` | Valor retirado na moeda de entrada |
| `unit_price_usd` | `NUMERIC(20,8)` | `NOT NULL CHECK (unit_price_usd > 0)` | Preço unitário de venda em USD |
| `amount_usd` | `NUMERIC(28,8)` | `NOT NULL CHECK (amount_usd > 0)` | Valor retirado em USD |
| `quantity` | `NUMERIC(20,8)` | `NOT NULL CHECK (quantity > 0)` | Quantidade equivalente vendida (`input_amount / input_unit_price`) |
| `note` | `VARCHAR(1000)` | `NULL` | Observação opcional sanitizada |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante de criação (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Última atualização (UTC) |

- **Índices**: `(owner_id, asset_class, asset_id, operation_date, created_at)` e `(owner_id, wallet_id, asset_class)`.
- **Regra de Validação Transacional (`FR-010`)**: Antes da inserção, bloqueia transacionalmente (`SELECT ... FOR UPDATE` sobre o escopo do ativo do `owner_id` ou lock lógico por `(owner_id, asset_class, asset_id)`) para impedir race condition de retiradas concorrentes excedendo o saldo disponível no portfólio ou na carteira de origem (incluindo `Sem Carteira`).

### 3.4 `pf_asset_settings` (Privacidade Camada 1 e Anotação por Ativo — `FR-016`, `FR-018`)
Mantém a configuração individual de ocultação (`hideable`) e a anotação livre no nível do ativo, totalmente desacopladas das anotações de cada lote em `pf_contributions`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador do registro |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `asset_id` | `UUID` | `NOT NULL` | ID canônico do ativo |
| `asset_class` | `VARCHAR(16)` | `NOT NULL CHECK (asset_class IN ('CRYPTO', 'US_STOCK'))` | Classe do ativo |
| `hideable` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Camada 1 de privacidade (`true` = ocultável pelo olho mestre) |
| `note` | `VARCHAR(2000)` | `NULL` | Anotação livre do ativo (sanitizada texto puro) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante de criação (UTC) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Última atualização (UTC) |

- **Unicidade**: `UNIQUE (owner_id, asset_class, asset_id)`.

### 3.5 `pf_view_preferences` (Preferências de Visualização do Portfólio — `FR-014`, `FR-016`, `FR-021`)
Persiste o estado de interface do Portfólio por `owner_id` (a moeda global `USD`/`BRL`/`EUR` é lida e sincronizada via `com.cryptostocks.shared.port.CurrencyPreferencePort`, garantindo consistência na navegação cruzada sem dependência direta em `platform` — Princípios I e V). Os favoritos unificados (`FR-019`) são persistidos em `sh_user_favorites` (`V006`, núcleo `shared`, com `owner_id` + RLS) e acessados exclusivamente via `com.cryptostocks.shared.port.FavoritePort`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `owner_id` | `UUID` | `PRIMARY KEY DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `active_asset_class` | `VARCHAR(16)` | `NOT NULL DEFAULT 'CRYPTO' CHECK (active_asset_class IN ('CRYPTO', 'US_STOCK'))` | Último ambiente ativo |
| `master_privacy_enabled` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Camada 2: estado do olho mestre global |
| `selected_wallet_ids` | `UUID[]` | `NOT NULL DEFAULT '{}'` | IDs das carteiras selecionadas no filtro (vazio + `include_unassigned_wallet = true` = todas) |
| `include_unassigned_wallet` | `BOOLEAN` | `NOT NULL DEFAULT TRUE` | Inclui operações `Sem Carteira` no filtro |
| `show_closed_positions` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Preferência de exibição da seção `Posições Encerradas` |
| `profitability_granularity` | `VARCHAR(16)` | `NOT NULL DEFAULT 'MONTHLY' CHECK (profitability_granularity IN ('WEEKLY', 'MONTHLY', 'YEARLY'))` | Granularidade ativa do gráfico de rentabilidade |
| `profitability_asset_id` | `UUID` | `NULL` | Ativo isolado no gráfico (`NULL` = comparativo todos os ativos) |
| `profitability_expanded` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Estado do modo Visualização Expandida |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Última atualização (UTC) |

### 3.6 `pf_profitability_snapshots` (Hipertabela TimescaleDB de Rentabilidade Histórica — `FR-021`)
Materializa pontos diários de rentabilidade histórica por `(owner_id, asset_class, wallet_scope_key, asset_id, snapshot_date)` para aceleração de consultas `WEEKLY`/`MONTHLY`/`YEARLY`, mantendo recomputação sob demanda ao registrar ou alterar lotes históricos.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `asset_class` | `VARCHAR(16)` | `NOT NULL CHECK (asset_class IN ('CRYPTO', 'US_STOCK'))` | Classe do ativo |
| `wallet_scope_key` | `VARCHAR(64)` | `NOT NULL` | `'ALL'` ou hash SHA-256 truncado do conjunto ordenado de carteiras + flag unassigned |
| `asset_id` | `UUID` | `NOT NULL` | UUID do ativo ou sentinela `00000000-0000-0000-0000-000000000000` (portfólio consolidado) |
| `snapshot_date` | `DATE` | `NOT NULL` | Data civil do ponto (coluna de particionamento da hipertabela) |
| `cost_basis_usd` | `NUMERIC(28,8)` | `NOT NULL CHECK (cost_basis_usd >= 0)` | Custo de aquisição proporcional acumulado na data |
| `market_value_usd` | `NUMERIC(28,8)` | `NOT NULL CHECK (market_value_usd >= 0)` | Valor de mercado na data (`qty × closePriceUsd`) |
| `return_pct` | `NUMERIC(10,4)` | `NOT NULL` | Rentabilidade percentual acumulada na data |
| `computed_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante de materialização (UTC) |

- **Chave Primária & TimescaleDB**: `PRIMARY KEY (owner_id, asset_class, wallet_scope_key, asset_id, snapshot_date)` (inclui obrigatoriamente `snapshot_date`); convertida via `SELECT create_hypertable('pf_profitability_snapshots', 'snapshot_date', chunk_time_interval => INTERVAL '30 days', if_not_exists => TRUE)`; compressão habilitada após 90 dias; retenção de 5 anos (`INTERVAL '1825 days'`). Nenhuma FK aponta para esta hipertabela.

### 3.7 `pf_idempotency_record` (Guarda de Idempotência para Mutações Financeiras — `V017`)
Garante semântica *exactly-once* lógica em `POST /api/v1/portfolio/contributions`, `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets`, gravada atomicamente na mesma transação ACID da mutação e isolada por `owner_id` + `FORCE ROW LEVEL SECURITY` para `app_user`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador interno do registro de idempotência |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular (RLS) |
| `idempotency_key` | `UUID` | `NOT NULL` | Valor do cabeçalho HTTP `Idempotency-Key` (UUID v4) |
| `operation_type` | `VARCHAR(64)` | `NOT NULL CHECK (operation_type IN ('CONTRIBUTION_CREATE', 'WITHDRAWAL_CREATE', 'WALLET_CREATE'))` | Operação financeira escopada |
| `request_payload_sha256` | `CHAR(64)` | `NOT NULL CHECK (request_payload_sha256 ~ '^[0-9a-f]{64}$')` | Hash SHA-256 em hex minúsculo do JSON canônico da requisição |
| `http_status` | `SMALLINT` | `NOT NULL CHECK (http_status IN (200, 201))` | Status HTTP original armazenado para replay |
| `response_body` | `JSONB` | `NOT NULL` | Payload JSON original retornado na primeira execução bem-sucedida |
| `created_at_utc` | `TIMESTAMPTZ` | `NOT NULL DEFAULT now()` | Instante UTC da gravação |
| `expires_at_utc` | `TIMESTAMPTZ` | `NOT NULL CHECK (expires_at_utc > created_at_utc)` | Instante UTC de expiração (padrão `created_at_utc + INTERVAL '24 hours'`) |

- **Unicidade & Índices**: `UNIQUE (owner_id, idempotency_key, operation_type)` (garante exclusão mútua sob concorrência via `ON CONFLICT` / violação de unicidade); índice `idx_pf_idempotency_expires (expires_at_utc)` para limpeza periódica de chaves expiradas.
- **Segurança & RLS (`V017__portfolio_idempotency.sql`)**: `ALTER TABLE pf_idempotency_record ENABLE ROW LEVEL SECURITY; ALTER TABLE pf_idempotency_record FORCE ROW LEVEL SECURITY;`, política `AS RESTRICTIVE FOR ALL TO app_user` validando `owner_id = NULLIF(current_setting('app.current_owner_id', true), '')::UUID` e `GRANT SELECT, INSERT, UPDATE, DELETE ON pf_idempotency_record TO app_user`.
- **Regras de Replay, Concorrência e Expiração**:
  - Antes de consultar/gravar, adquirir lock transacional `pg_advisory_xact_lock(hashtext(owner_id || ':' || idempotency_key || ':' || operation_type))` e remover eventuais linhas expiradas (`expires_at_utc <= now()`) para a mesma chave antes de re-executar (`DELETE` + `INSERT`) sob `UNIQUE (owner_id, idempotency_key, operation_type)`.
  - Chave inexistente (ou expirada): executa a mutação financeira e persiste `pf_idempotency_record` na mesma transação, retornando `201 Created`.
  - Chave existente com `request_payload_sha256` **idêntico**: não reexecuta a escrita e retorna replay determinístico (`200`/`201`) com o mesmo `response_body` armazenado.
  - Chave existente com `request_payload_sha256` **divergente**: aborta sem mutar o ledger e retorna `409 Conflict` em RFC 9457 `ProblemDetail` com `code: "IDEMPOTENCY_CONFLICT"`.

---

## 4. Entidades de Domínio Derivadas (Não Persistidas — Projeções Determinísticas)

- **`ConsolidatedPosition`** (`Panorama Geral`): Calculada em `PositionCalculator` por `(assetClass, assetId)` no escopo filtrado, contendo `currentPrice`, `netQuantity`, `totalContributed`, `currentBalance`, `weightedAveragePrice`, `profitLossAmount`, `profitLossPct`, `trendSignal`, `hideable`, `hasAssetNote`, `status (ACTIVE | CLOSED)`.
- **`PortfolioHeaderSummary`**: Soma consolidada sobre as posições ativas **visíveis** no escopo filtrado: `totalContributed`, `currentBalance`, `profitLossAmount (= currentBalance - totalContributed)`, `profitLossPct`.
- **`AllocationSlice`**: Percentual `weightPct` (`NUMERIC(10,4)`) sobre `currentBalance` total dos ativos ativos visíveis, normalizado pelo método *Largest Remainder* para somar rigorosamente `100.00%`.
- **`WalletPerformanceSummary`**: Agrega `totalContributed`, `currentBalance`, `profitLossAmount`, `profitLossPct` e `activeAssetCount` por carteira com aportes vinculados (incluindo o bucket `Sem Carteira` quando aplicável).
- **`AssetLedgerEntry`** (`sealed interface` Java 25): `ContributionLedgerItem` | `WithdrawalLedgerItem`, ordenados cronologicamente com desempenho individual calculado frente à cotação atual.

---

## 5. Máquinas de Estado e Transições de Ciclo de Vida

### 5.1 Estado de Posição do Ativo (`ACTIVE` ↔ `CLOSED`)

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: 1o Aporte valido (qty > 0)
    ACTIVE --> ACTIVE: Novo aporte / Edicao de lote / Retirada parcial (qty > 0)
    ACTIVE --> CLOSED: Retirada total (qty == 0) ou exclusao do ultimo lote com historico
    CLOSED --> ACTIVE: Novo aporte no ativo ou exclusao de retirada total (qty > 0)
    CLOSED --> [*]: Exclusao de todas as operacoes historicas do ativo
```

- **Ativa (`ACTIVE`)**: Aparece no `Panorama Geral`, compõe os KPIs do cabeçalho (se visível na privacidade), aparece no gráfico de `Distribuição` e é elegível no seletor de `Retirada`.
- **Encerrada (`CLOSED` — `Posições Encerradas`)**: Oculta do `Panorama Geral` ativo e da `Distribuição` (`FR-006`, `Edge Case 7`); consultável no filtro/seção `Posições Encerradas` com seu extrato completo no `Detalhamento dos Aportes`; inelegível para novas retiradas até que novo aporte reabra saldo positivo.

### 5.2 Estado de Vínculo de Carteira (`ASSIGNED` ↔ `UNASSIGNED / Sem Carteira`)

```mermaid
stateDiagram-v2
    [*] --> ASSIGNED: Aporte criado vinculado a carteira ativa
    [*] --> UNASSIGNED: Aporte criado sem carteira (quando aplicavel)
    ASSIGNED --> ASSIGNED: Edicao do lote reatribuindo para outra carteira (se saldo origem >= 0)
    ASSIGNED --> UNASSIGNED: Exclusao nao-destrutiva da carteira (aportes + retiradas migrados atomicamente)
    UNASSIGNED --> ASSIGNED: Edicao do lote reatribuindo para carteira ativa (se saldo Sem Carteira >= 0)
```

---

## 6. Plano de Migrações Flyway (`V010` – `V019` e Sub-versões Pós-Faixa)

| Script Flyway | Responsabilidade | Observações de Segurança e Precisão |
|---|---|---|
| `V010__portfolio_create_wallets.sql` | Cria `pf_wallets`, índice único `(owner_id, normalized_name)` e `CHECK` de nome não vazio | `owner_id UUID NOT NULL DEFAULT ...` |
| `V011__portfolio_create_contributions.sql` | Cria `pf_contributions`, `CHECK`s financeiros (`gross > 0`, `0 <= fee < gross`, `unit_price > 0`, `net_quantity > 0`), FK `wallet_id -> pf_wallets (ON DELETE SET NULL)` e índices | `NUMERIC(20,8)` / `NUMERIC(28,8)`, `TIMESTAMPTZ` UTC |
| `V012__portfolio_create_withdrawals.sql` | Cria `pf_withdrawals`, `CHECK`s (`unit_price > 0`, `amount > 0`, `quantity > 0`), FK `wallet_id -> pf_wallets (ON DELETE SET NULL)` e índices | Permite `wallet_id IS NULL` (`Sem Carteira`) |
| `V013__portfolio_create_asset_settings.sql` | Cria `pf_asset_settings` (`hideable`, `note`) e `UNIQUE (owner_id, asset_class, asset_id)` | Privacidade Camada 1 + anotação do ativo |
| `V014__portfolio_create_view_preferences.sql` | Cria `pf_view_preferences` (`master_privacy_enabled`, filtros, granularidade, modo expandido) | Privacidade Camada 2 + persistência de visualização |
| `V015__portfolio_create_profitability_snapshots.sql` | Cria hipertabela TimescaleDB `pf_profitability_snapshots` (chunks de 30d, compressão 90d, retenção 5 anos) | PK inclui `snapshot_date`; sem FKs de entrada |
| `V016__portfolio_enable_rls_and_app_grants.sql` | Habilita `ENABLE/FORCE ROW LEVEL SECURITY`, cria políticas `owner_isolation` `AS RESTRICTIVE` para `app_user` e concede `SELECT, INSERT, UPDATE, DELETE` nas tabelas `pf_*` criadas em `V010`–`V015` | Impede BOLA/IDOR no nível do PostgreSQL |
| `V017__portfolio_idempotency.sql` | Cria `pf_idempotency_record` (`UNIQUE (owner_id, idempotency_key, operation_type)`, índice `expires_at_utc`), habilita `ENABLE/FORCE ROW LEVEL SECURITY`, cria política `owner_isolation` `AS RESTRICTIVE` e concede `SELECT, INSERT, UPDATE, DELETE` para `app_user` | Protege `POST /api/v1/portfolio/contributions`, `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets` contra duplicidade e conflito de payload SHA-256 |
| `V018` – `V019` | Reservados para evoluções incrementais da Feature 001 | Garantia zero-colisão com `V020` (`radar`) |
| `V019_1__...`, `V019_2__...` | **Política oficial pós-faixa**: após esgotamento do bloco primário `V010`–`V019`, futuras migrações do módulo `portfolio` **DEVEM** usar sub-versões Flyway (`V019_1__...`, `V019_2__...`) | Jamais cruzar para faixas alocadas a outros módulos (`V020`+) |
