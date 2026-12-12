# Modelo de Dados e Esquema PostgreSQL 18 (+ TimescaleDB): Fundação `shared` (`V001`–`V009`) e `platform` (`V070`–`V079`)

**Feature**: `007-social-noticias-plataforma`  
**Banco de Dados**: PostgreSQL 18 + TimescaleDB `2.31.2` (`timescale/timescaledb:2.31.2-pg18`)  
**Versionamento**: Exclusivamente **Flyway `13.13.0`** (`spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`)  
**Precisão & Tempo (Princípio II)**: ZERO `DOUBLE PRECISION` / `REAL` / `double` / `float`; 100% `NUMERIC(20,8)` / `NUMERIC(28,8)` / `NUMERIC(10,4)` e `TIMESTAMPTZ` (UTC) / `DATE`.  
**Isolamento Inter-Módulos (Princípio I)**: ZERO chaves estrangeiras (FKs) ou `JOIN`s SQL atravessando fronteiras entre tabelas `pl_*` e `sh_*` (ou tabelas de outros módulos `pf_*`, `rd_*`, `mn_*`, `st_*`, `bb_*`, `ta_*`).

---

## 1. Política Global de Segurança em Nível de Linha (RLS) e Papel `app_user`

Todas as tabelas pertencentes ao usuário na plataforma adotam o padrão canônico de titularidade pronta para Fase 2 (Princípio III / Gate G3):

- **Papel de Migração (`migrator`)**: executa scripts Flyway `V001`–`V079` e possui propriedade DDL das tabelas.
- **Papel de Runtime (`app_user`)**: usuário não-superusuário com atributo `NOBYPASSRLS` utilizado pelo pool HikariCP do Spring Boot, recebendo exclusivamente `SELECT, INSERT, UPDATE, DELETE` nas tabelas operacionais (e `USAGE` nas sequências).
- **Constante de Titularidade da Fase 1**: `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'`.
- **Vínculo Transacional Seguro para HikariCP**: a cada início de transação, `RlsJpaTransactionManager` executa `SELECT set_config('app.current_owner_id', :ownerId, true)` (`is_local = true`), vinculado a partir de `ScopedValue<OwnerId>` no `OwnerContextPort`, e lido pelas políticas RLS por meio da função auxiliar `sh_current_owner_id()` criada em `V004__shared_rls_helpers_and_reference_seed.sql`.

### Padrão DDL Canônico de RLS Aplicado às Tabelas Pessoais (`sh_user_favorites`, `pl_global_preference`, `pl_deep_chart_analysis`)

```sql
ALTER TABLE <tabela_pessoal> ENABLE ROW LEVEL SECURITY;
ALTER TABLE <tabela_pessoal> FORCE ROW LEVEL SECURITY;

CREATE POLICY owner_isolation ON <tabela_pessoal>
    AS RESTRICTIVE
    FOR ALL
    TO app_user
    USING (owner_id = sh_current_owner_id())
    WITH CHECK (owner_id = sh_current_owner_id());
-- onde sh_current_owner_id() (V004) encapsula NULLIF(current_setting('app.current_owner_id', true), '')::UUID
```

---

## 2. Alocação Flyway do Núcleo Compartilhado `shared` (`V001`–`V009`, prefixo `sh_`)

> **Nota de Consolidação de Preferências**: Para evitar duplicação entre `sh_user_preferences` e `pl_global_preference`, a persistência de preferências globais (moeda padrão `USD`, módulo ativo e fuso horário) reside exclusivamente em **`pl_global_preference`** (`V070`, pertencente ao módulo `platform`), sendo exposta a todos os demais módulos via porta pública `CurrencyPreferencePort` (conforme Princípio I e Mapa Canônico da Constituição).

| Script Flyway | Objetos Criados | Tipo / RLS | Finalidade Transversal |
|---|---|---|---|
| `V001__shared_extensions_and_roles.sql` | Extensões `timescaledb`, `pgcrypto`; concessões de privilégios para `app_user` (`NOBYPASSRLS`) | Infraestrutura DB | Base operacional PostgreSQL 18 + TimescaleDB + RLS |
| `V002__shared_event_publication.sql` | `event_publication` (+ índices em `completion_date`, `publication_date`) | Infraestrutura Spring Modulith | Transactional Outbox do Spring Modulith `2.1.2` para eventos inter-módulos |
| `V003__shared_assets_and_fx.sql` | `sh_assets`, `sh_fx_rates`, `sh_fx_rate_history` *(hypertable)* | Mercado Global (sem RLS) | Catálogo canônico de ativos (Cripto Top 250, US Top 200+, B3 Top 100), pares disponíveis e câmbio `USD`/`BRL`/`EUR` |
| `V004__shared_rls_helpers_and_reference_seed.sql` | Funções auxiliares SQL `sh_current_owner_id()` / `sh_set_current_owner_id(UUID)` (`app.current_owner_id` helper) e seed de referência inicial em `sh_assets` / `sh_fx_rates` | Infraestrutura RLS & Referência | Padroniza a leitura segura de `app.current_owner_id` nas políticas `FORCE ROW LEVEL SECURITY` e semeia ativos/pares canônicos de referência — **ZERO tabelas duplicadas de cotações ou OHLCV** |
| `V005__shared_data_source_status.sql` | `sh_data_source_status` | Telemetria Global (sem RLS) | Saúde, frescor (`last_success_at`), circuito e cotas dos provedores gratuitos compartilhados |
| `V006__shared_user_favorites.sql` | `sh_user_favorites` | **Usuário (`owner_id` + RLS)** | Favoritos unificados de ativos compartilhados entre Portfólio (`001`) e Radar (`002`) |
| `V007`–`V009` | *(Reservados para evoluções do núcleo `shared`)* | N/A | Margem de segurança sem colidir com `V010` (`portfolio`) |

> **Política Oficial de Subversionamento Pós-Bloco Flyway**: Após o esgotamento do bloco primário de qualquer módulo (`V001`–`V009` `shared`, `V010`–`V019` `001`, `V020`–`V029` `002`, `V030`–`V039` `003`, `V040`–`V049` `004`, `V050`–`V059` `005`, `V060`–`V069` `006`, `V070`–`V079` `007`), futuras migrações **DEVEM** utilizar sub-versões Flyway ancoradas no último número do respectivo bloco (`V009_1__...`, `V049_1__...`, `V079_1__...`), **nunca** cruzando para o intervalo de outro módulo.

### 2.1 Tabelas Principais de `shared` (`sh_*` e `event_publication`)

#### `event_publication` (`V002`)
Tabela padrão do Spring Modulith JDBC Event Publication Registry:
- `id UUID PRIMARY KEY`
- `listener_id VARCHAR(512) NOT NULL`
- `event_type VARCHAR(512) NOT NULL`
- `serialized_event TEXT NOT NULL`
- `publication_date TIMESTAMPTZ NOT NULL`
- `completion_date TIMESTAMPTZ NULL`
- Índices: `idx_event_publication_incomplete (completion_date) WHERE completion_date IS NULL` e `idx_event_publication_serialized (serialized_event, event_type)`.

#### `sh_assets` (`V003`)
Registro mestre transversal de ativos (evita duplicação de metadados e viabiliza consistência de moeda/par):
- `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
- `symbol VARCHAR(24) NOT NULL` (ex.: `BTC`, `POPCAT`, `NVDA`, `PETR4`)
- `market_type VARCHAR(16) NOT NULL` (`CRYPTO`, `US_STOCK`, `B3_STOCK`, `ETF`, `INDEX`)
- `display_name VARCHAR(160) NOT NULL`
- `primary_quote_currency VARCHAR(3) NOT NULL DEFAULT 'USD'` (`USD`, `BRL`, `EUR`)
- `available_quote_currencies TEXT[] NOT NULL DEFAULT ARRAY['USD']` (lista determinística de pares líquidos suportados, ex.: `['USD','BRL']` para `BTC`; `['USD']` para `POPCAT` e `NVDA`; `['BRL']` para `PETR4`)
- `is_stablecoin BOOLEAN NOT NULL DEFAULT FALSE`
- `market_cap_rank INTEGER NULL`
- `coingecko_id VARCHAR(120) NULL`, `binance_symbol VARCHAR(32) NULL`, `cik VARCHAR(16) NULL`
- `active BOOLEAN NOT NULL DEFAULT TRUE`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`, `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- Restrição: `UNIQUE (symbol, market_type)`; índice GIN em `available_quote_currencies` e busca case-insensitive em `(LOWER(symbol), LOWER(display_name))`.

#### `sh_fx_rates` e `sh_fx_rate_history` (`V003`)
- `sh_fx_rates`: `pair_code VARCHAR(10) PRIMARY KEY` (`USD_BRL`, `EUR_BRL`, `EUR_USD`, `USD_EUR`), `rate NUMERIC(20,8) NOT NULL CHECK (rate > 0)`, `daily_change_pct NUMERIC(10,4) NULL`, `source_provider VARCHAR(40) NOT NULL`, `as_of TIMESTAMPTZ NOT NULL`, `stale BOOLEAN NOT NULL DEFAULT FALSE`, `updated_at TIMESTAMPTZ NOT NULL`.
- `sh_fx_rate_history` *(TimescaleDB hypertable, `chunk_time_interval => INTERVAL '30 days'`) *: `pair_code VARCHAR(10) NOT NULL`, `recorded_at TIMESTAMPTZ NOT NULL`, `rate NUMERIC(20,8) NOT NULL`, `PRIMARY KEY (pair_code, recorded_at)`.

#### Funções Auxiliares de RLS e Seed de Referência (`V004` — `V004__shared_rls_helpers_and_reference_seed.sql`)
- **`sh_current_owner_id() RETURNS UUID`** (`LANGUAGE sql STABLE`, `GRANT EXECUTE TO app_user`): encapsula `SELECT NULLIF(current_setting('app.current_owner_id', true), '')::UUID`, fornecendo um ponto único, auditável e imune a erros de string vazia para todas as políticas `FORCE ROW LEVEL SECURITY` da plataforma (`sh_user_favorites`, `pl_*`, `pf_*`, `mn_*`).
- **`sh_set_current_owner_id(p_owner_id UUID) RETURNS VOID`** (`LANGUAGE sql VOLATILE`, `GRANT EXECUTE TO app_user`): encapsula `SELECT set_config('app.current_owner_id', p_owner_id::text, true)` (`is_local = true`, escopado estritamente à transação atual).
- **Seed de Referência Compartilhado (Idempotente via `ON CONFLICT DO NOTHING`)**: popula registros canônicos base em `sh_assets` (principais pares de referência Cripto/EUA/B3 com `available_quote_currencies` determinístico para evitar redirecionamentos acidentais para `BRL`) e linhas iniciais de pares cambiais em `sh_fx_rates` (`USD_BRL`, `EUR_BRL`, `EUR_USD`, `USD_EUR`, marcados como `stale = TRUE` até o primeiro ciclo do coletor FX).
- **Fronteira Única de Cotações e OHLCV (Single Sources of Truth — ZERO Duplicação)**: `shared` (`V001`–`V009`) **NÃO** cria nem duplica tabelas de cotações spot ou candles OHLCV. As únicas Fontes da Verdade (*Single Sources of Truth*) para cotações e histórico OHLCV pertencem exclusivamente aos seus módulos proprietários:
  - **`002 radar`**: `rd_ohlcv_candle` e snapshots de criptomoedas, expostos via `com.cryptostocks.radar.api.CryptoMarketDataPort`;
  - **`004 stocks`**: `st_stock_quote_snapshot` e `st_stock_ohlcv_daily`, expostos via `com.cryptostocks.stocks.api.UsStocksMarketDataPort`;
  - **`005 bubble`**: `bb_b3_quote_snapshot` (cotações de ações B3).
  *(Manter `V004` dedicada a helpers RLS e seed de referência preserva `V005__shared_data_source_status.sql` e `V006__shared_user_favorites.sql` intactas e sem quebrar nenhuma referência cruzada em `001`/`002`.)*

#### `sh_data_source_status` (`V005`)
- `source_key VARCHAR(48) PRIMARY KEY` (ex.: `BINANCE_PUBLIC`, `COINGECKO_DEMO`, `FINNHUB_FREE`, `SEC_EDGAR`, `YAHOO_FINANCE`, `BRAPI_B3`, `BLUESKY_PUBLIC`, `RSS_AGGREGATOR`, `GEMINI_FREE_AI`, `OLLAMA_LOCAL_AI`)
- `domain_owner VARCHAR(32) NOT NULL` (`SHARED`, `RADAR`, `STOCKS`, `BUBBLE`, `PLATFORM`)
- `status VARCHAR(32) NOT NULL` (`OPERATIONAL`, `DEGRADED`, `RATE_LIMITED`, `UNAVAILABLE`, `DISABLED`)
- `last_success_at TIMESTAMPTZ NULL`, `last_attempt_at TIMESTAMPTZ NULL`, `next_retry_at TIMESTAMPTZ NULL`
- `consecutive_failures INTEGER NOT NULL DEFAULT 0`, `detail_message VARCHAR(400) NULL`, `updated_at TIMESTAMPTZ NOT NULL`.

#### `sh_user_favorites` (`V006`, **`owner_id` + RLS**)
- `owner_id UUID NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'`
- `asset_id UUID NOT NULL REFERENCES sh_assets(id) ON DELETE CASCADE`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `PRIMARY KEY (owner_id, asset_id)` + `ENABLE/FORCE ROW LEVEL SECURITY` (`owner_isolation`).

---

## 3. Alocação Flyway do Módulo `platform` (`V070`–`V079`, prefixo `pl_`)

| Script Flyway | Tabelas Criadas | Tipo / RLS | Requisitos Cobertos |
|---|---|---|---|
| `V070__platform_navigation_and_preferences.sql` | `pl_navigation_module`, `pl_global_preference` | `pl_navigation_module`: Global; `pl_global_preference`: **`owner_id` + RLS** | `FR-001`–`FR-005`, US1 |
| `V071__platform_social_intelligence.sql` | `pl_social_source_status`, `pl_social_signal`, `pl_social_influencer` | Mercado Social Global (sem RLS) | `FR-006`–`FR-010`, US2 |
| `V072__platform_market_news.sql` | `pl_news_item`, `pl_news_asset_mention` | Notícias Global (sem RLS) | `FR-011`–`FR-014`, US3 |
| `V073__platform_deep_chart_analysis.sql` | `pl_deep_chart_analysis` | **Usuário (`owner_id` + RLS)** | `FR-015`–`FR-019`, US4 |
| `V074`–`V079` | *(Reservados para evoluções do módulo `platform`; após `V079`, evoluir via sub-versões `V079_1__...`, `V079_2__...`)* | N/A | Espaço seguro sem colidir com outros módulos |

---

## 4. Detalhamento das Entidades de `platform` (`pl_*`)

### 4.1 `pl_navigation_module` (`V070`)
Define a estrutura oficial da Barra de Navegação Global Unificada (incluindo tela inicial padrão `Portfólio` e submenus `Monitor → Notícias / Money Flow / Topo Hunter`).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `module_key` | `VARCHAR(40)` | `PRIMARY KEY` | Identificador estável (`PORTFOLIO`, `RADAR`, `STOCKS`, `BUBBLE`, `TECHNICAL_ANALYSIS`, `SOCIAL`, `DEEP_CHART`, `MONITOR`, `MONITOR_ALERTS`, `NEWS`, `MONEY_FLOW`, `TOPO_HUNTER`) |
| `parent_key` | `VARCHAR(40)` | `NULL REFERENCES pl_navigation_module(module_key)` | `MONITOR` para os submenus `MONITOR_ALERTS`, `NEWS`, `MONEY_FLOW` e `TOPO_HUNTER` |
| `label_pt_br` | `VARCHAR(60)` | `NOT NULL` | Rótulo exibido na barra (`Portfólio`, `Radar`, `Stocks`, `Bubble`, `Análise Técnica`, `Social`, `Deep Chart`, `Monitor`, `Alertas`, `Notícias`, `Money Flow`, `Topo Hunter`) |
| `route_path` | `VARCHAR(120)` | `NOT NULL` | Rota SPA (`/portfolio`, `/radar`, `/stocks`, `/bubble`, `/technical-analysis`, `/social`, `/deep-chart`, `/monitor`, `/monitor/news`, `/monitor/money-flow`, `/monitor/topo-hunter`) |
| `display_order` | `SMALLINT` | `NOT NULL` | Ordem fixa na barra desktop e no drawer mobile |
| `is_default_landing` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` exclusivamente para `PORTFOLIO` (índice único parcial `WHERE is_default_landing = TRUE`) |
| `availability_status` | `VARCHAR(24)` | `NOT NULL CHECK IN ('AVAILABLE','FUTURE_EXTENSION')` | `AVAILABLE` para módulos ativos; `FUTURE_EXTENSION` para `MONEY_FLOW` e `TOPO_HUNTER` |
| `future_notice_pt_br` | `VARCHAR(300)` | `NULL` | Mensagem informativa clara exibida para submenus de extensão futura |

Seed inicial versionado na própria `V070` com todos os 8 itens principais e submenus do `Monitor`, garantindo 100% de acesso irrestrito sem flags de plano/assinatura (`FR-001`, `FR-002`).

### 4.2 `pl_global_preference` (`V070`, **`owner_id` + RLS**)
Armazena preferências globais da instância por titular, garantindo `USD` como moeda inicial padrão e persistência entre recarregamentos/navegação cruzada.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `owner_id` | `UUID` | `PRIMARY KEY DEFAULT '00000000-0000-0000-0000-000000000001'` | Chave de titularidade protegida por `FORCE ROW LEVEL SECURITY` |
| `preferred_currency` | `VARCHAR(3)` | `NOT NULL DEFAULT 'USD' CHECK IN ('USD','BRL','EUR')` | Moeda global de exibição e cotação (`USD` padrão inicial) |
| `last_active_module` | `VARCHAR(40)` | `NOT NULL DEFAULT 'PORTFOLIO'` | Último contexto de módulo navegado |
| `display_timezone` | `VARCHAR(64)` | `NOT NULL DEFAULT 'America/Sao_Paulo'` | Fuso horário IANA explícito para apresentação de horários |
| `version` | `INTEGER` | `NOT NULL DEFAULT 0` | Controle otimista de concorrência (`@Version`) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Criação em UTC |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Última atualização em UTC |

**Regras de Validação**:
- `preferred_currency` aceita estritamente o enum `CurrencyCode` (`USD`, `BRL`, `EUR`).
- `display_timezone` validado contra `ZoneId.getAvailableZoneIds()`.
- Em ambiente novo/limpo (nenhum registro prévio para o `owner_id`), o serviço cria/retorna de forma idempotente `preferred_currency = 'USD'` e `last_active_module = 'PORTFOLIO'` sem erros (`FR-004`).

### 4.3 `pl_social_source_status` (`V071`)
Modela de forma explícita e auditável o estado de disponibilidade de cada rede/fonte social externa (incluindo degradação regional/paga para X/Twitter).

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `source_code` | `VARCHAR(32)` | `PRIMARY KEY` | `BLUESKY_PUBLIC`, `COINGECKO_TRENDING`, `REDDIT_OAUTH`, `X_TWITTER` |
| `display_name` | `VARCHAR(80)` | `NOT NULL` | Nome amigável (`Bluesky (Público)`, `CoinGecko Trending`, `Reddit (OAuth2)`, `X / Twitter`) |
| `source_tier` | `VARCHAR(24)` | `NOT NULL CHECK IN ('FREE_PUBLIC','OPTIONAL_FREE_AUTH','RESTRICTED_OR_PAID')` | Classificação de acesso gratuito |
| `availability_status` | `VARCHAR(32)` | `NOT NULL CHECK IN ('OPERATIONAL','DEGRADED','RATE_LIMITED','UNAVAILABLE_REGIONAL','UNAVAILABLE_PAID_ONLY','DISABLED')` | Estado atual da fonte |
| `is_degraded` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Indica se o bloco dependente da fonte deve exibir aviso parcial |
| `user_notice_pt_br` | `VARCHAR(400)` | `NULL` | Aviso transparente para o usuário (ex.: indisponibilidade regional/acesso pago do X/Twitter) |
| `last_success_at` | `TIMESTAMPTZ` | `NULL` | Última coleta válida concluída (UTC) |
| `last_attempt_at` | `TIMESTAMPTZ` | `NULL` | Última tentativa de coleta (UTC) |
| `next_retry_at` | `TIMESTAMPTZ` | `NULL` | Próxima janela elegível para nova tentativa |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Carimbo da última transição de status (UTC) |

**Transições de Estado da Fonte Social (`pl_social_source_status`)**:
- `OPERATIONAL` → `DEGRADED` / `RATE_LIMITED` / `UNAVAILABLE_REGIONAL` (ao detectar HTTP `403`/`451`/`429`, erro de conexão/bloqueio DNS ou abertura do `CircuitBreaker`).
- `DEGRADED` / `RATE_LIMITED` / `UNAVAILABLE_REGIONAL` → `OPERATIONAL` (no próximo ciclo de 30 min ou acionamento manual de *tentar novamente* bem-sucedido).
- `X_TWITTER` inicia em `UNAVAILABLE_PAID_ONLY` (ou transiciona para `UNAVAILABLE_REGIONAL` em simulação de bloqueio regional) com `is_degraded = true`, isolando o aviso exclusivamente ao painel da fonte sem afetar o ranking agregado das demais fontes (`FR-009`).

### 4.4 `pl_social_signal` e `pl_social_influencer` (`V071`)
Registram o ranking de atenção comunitária em ciclo consolidado de 30 minutos (Bluesky Public AppView e fontes públicas sem cota a cada 30 min; CoinGecko `/api/v3/search/trending` em cache de `60 min` = `720 req/mês`, reconciliado com `002 radar`) e os principais influenciadores públicos associados a cada criptoativo.

#### `pl_social_signal`
| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador do registro |
| `asset_symbol` | `VARCHAR(24)` | `NOT NULL UNIQUE` | Símbolo canônico em maiúsculas (`DOGE`, `SUI`, `PEPE`, `TON`, `POPCAT`) — sem FK inter-módulo |
| `asset_name` | `VARCHAR(120)` | `NOT NULL` | Nome do criptoativo (sanitizado) |
| `rank_position` | `INTEGER` | `NOT NULL CHECK (rank_position >= 1)` | Posição atual no ranking de engajamento |
| `mention_count` | `INTEGER` | `NOT NULL CHECK (mention_count >= 0)` | Quantidade de menções na janela de coleta |
| `interaction_count` | `BIGINT` | `NOT NULL CHECK (interaction_count >= 0)` | Soma de curtidas, republicações e respostas |
| `engagement_score` | `NUMERIC(10,4)` | `NOT NULL CHECK (engagement_score >= 0)` | Índice composto determinístico de atenção comunitária (`BigDecimal`, zero `double`) |
| `activity_delta_pct` | `NUMERIC(10,4)` | `NULL` | Variação percentual de atividade social frente ao snapshot anterior (`NUMERIC(10,4)`) |
| `trending_rank` | `INTEGER` | `NULL` | Posição no CoinGecko Trending quando presente |
| `contributing_sources` | `TEXT[]` | `NOT NULL` | Fontes ativas que compuseram o sinal (ex.: `['BLUESKY_PUBLIC','COINGECKO_TRENDING']`) |
| `snapshot_at` | `TIMESTAMPTZ` | `NOT NULL` | Carimbo UTC da última leitura válida |
| `stale` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | `TRUE` quando servido via *stale-while-revalidate* |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Carimbo UTC de persistência |

Índices: `idx_pl_social_signal_rank (rank_position ASC)`, `idx_pl_social_signal_engagement (engagement_score DESC)`, `idx_pl_social_signal_delta (activity_delta_pct DESC NULLS LAST)`.

#### `pl_social_influencer`
| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador do influenciador no snapshot do ativo |
| `signal_id` | `UUID` | `NOT NULL REFERENCES pl_social_signal(id) ON DELETE CASCADE` | FK intra-módulo para `pl_social_signal` |
| `asset_symbol` | `VARCHAR(24)` | `NOT NULL` | Símbolo do criptoativo associado |
| `source_network` | `VARCHAR(32)` | `NOT NULL` | Rede de origem (`BLUESKY_PUBLIC`, `REDDIT_OAUTH`) |
| `profile_handle` | `VARCHAR(120)` | `NOT NULL` | Handle sanitizado (ex.: `@analista.bsky.social`) |
| `display_name` | `VARCHAR(160)` | `NOT NULL` | Nome de exibição sanitizado |
| `profile_url` | `VARCHAR(500)` | `NOT NULL CHECK (profile_url LIKE 'https://%')` | URL externa validada estritamente `https://` |
| `follower_count` | `BIGINT` | `NOT NULL DEFAULT 0 CHECK (follower_count >= 0)` | Alcance (seguidores públicos) |
| `interaction_total` | `BIGINT` | `NOT NULL DEFAULT 0 CHECK (interaction_total >= 0)` | Interações geradas sobre o ativo |
| `mention_count` | `INTEGER` | `NOT NULL DEFAULT 1 CHECK (mention_count >= 1)` | Menções recentes ao ativo |
| `relevance_score` | `NUMERIC(10,4)` | `NOT NULL CHECK (relevance_score >= 0)` | Indicador determinístico de alcance/relevância (`BigDecimal`) |
| `captured_at` | `TIMESTAMPTZ` | `NOT NULL` | Instante UTC da captura |

Restrição e índice: `UNIQUE (signal_id, source_network, profile_handle)` e `idx_pl_social_influencer_asset_rel (asset_symbol, relevance_score DESC)`.

### 4.5 `pl_news_item` e `pl_news_asset_mention` (`V072`)
Central curada de notícias de mercado acessível via `Monitor → Notícias`.

> **Fronteira Explícita de Notícias (`007 platform` vs `004 stocks`)**: `pl_news_item` (`007`) ingere exclusivamente o **feed unificado de notícias Macro e Cripto** (RSS/Atom direto de publishers cripto/macro com XXE desabilitado + Finnhub `/news?category=general,crypto`), enquanto `st_stock_news` (`004`) detém exclusivamente **notícias corporativas e específicas por ticker de ações dos EUA** via Finnhub `/company-news` + SEC EDGAR 8-K — **ZERO coleta duplicada** dos mesmos feeds RSS/Atom ou SEC EDGAR 8-K.

#### `pl_news_item`
| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador da notícia |
| `canonical_url` | `VARCHAR(1000)` | `NOT NULL CHECK (canonical_url LIKE 'https://%')` | URL externa validada (`https://` obrigatório) |
| `url_hash` | `CHAR(64)` | `NOT NULL UNIQUE` | `SHA-256` da URL canônica para deduplicação idempotente |
| `title` | `VARCHAR(300)` | `NOT NULL` | Título sanitizado (plain text via OWASP HTML Sanitizer) |
| `summary` | `VARCHAR(1500)` | `NOT NULL` | Resumo objetivo sanitizado (zero HTML executável) |
| `source_name` | `VARCHAR(100)` | `NOT NULL` | Nome do veículo cripto/macro (`CoinDesk`, `Cointelegraph`, `Decrypt`, `CNBC`, `InfoMoney`, `Finnhub`) |
| `source_host` | `VARCHAR(255)` | `NOT NULL` | Domínio de origem para aviso de redirecionamento externo |
| `categories` | `TEXT[]` | `NOT NULL` | Temas (`CRYPTO`, `STOCKS`, `MACRO`, `B3`, `REGULATION`) |
| `language` | `VARCHAR(10)` | `NOT NULL DEFAULT 'en'` | Idioma da publicação original (`pt-BR`, `en`) |
| `published_at` | `TIMESTAMPTZ` | `NOT NULL` | Data/hora original de publicação em UTC |
| `fetched_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Instante UTC de ingestão |

Índices: `idx_pl_news_item_published_desc (published_at DESC)`, índice GIN `idx_pl_news_item_categories USING GIN (categories)`.

#### `pl_news_asset_mention`
| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `news_id` | `UUID` | `NOT NULL REFERENCES pl_news_item(id) ON DELETE CASCADE` | FK intra-módulo para `pl_news_item` |
| `asset_symbol` | `VARCHAR(24)` | `NOT NULL` | Ticker canônico citado (`BTC`, `ETH`, `NVDA`, `PETR4`) |
| `market_type` | `VARCHAR(16)` | `NOT NULL CHECK IN ('CRYPTO','US_STOCK','B3_STOCK','ETF','INDEX')` | Classe do ativo citado para roteamento correto ao gráfico/detalhe |
| `display_label` | `VARCHAR(80)` | `NOT NULL` | Rótulo exibido na *tag* clicável (ex.: `Bitcoin (BTC)`, `Nvidia (NVDA)`) |

Chave e índice: `PRIMARY KEY (news_id, asset_symbol, market_type)` e `idx_pl_news_mention_symbol (UPPER(asset_symbol), news_id)` para filtragem sub-segundo por ativo/ticker (`SC-005`).

### 4.6 `pl_deep_chart_analysis` (`V073`, **`owner_id` + RLS**)
Histórico recente de leituras técnicas automatizadas sob demanda por imagem no módulo `Deep Chart`.

| Coluna | Tipo PostgreSQL | Restrições | Descrição |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY DEFAULT gen_random_uuid()` | Identificador único da análise |
| `owner_id` | `UUID` | `NOT NULL DEFAULT '00000000-0000-0000-0000-000000000001'` | Titular protegido por `FORCE ROW LEVEL SECURITY` |
| `status` | `VARCHAR(36)` | `NOT NULL` | Estado da máquina de estados (`UPLOADED`, `VALIDATING`, `PROCESSING`, `COMPLETED`, `COMPLETED_PARTIAL_NO_SCALE`, `REJECTED_NOT_CHART`, `REJECTED_UNREADABLE`, `FAILED_AI_QUOTA`, `FAILED_PROVIDER`) |
| `sanitized_image_key` | `UUID` | `NOT NULL UNIQUE` | Identificador UUID do arquivo re-codificado salvo fora do webroot (nunca nome do usuário) |
| `detected_original_mime` | `VARCHAR(64)` | `NOT NULL` | MIME real detectado via *magic bytes* + Tika (`image/png`, `image/jpeg`, `image/webp`) |
| `sanitized_mime_type` | `VARCHAR(32)` | `NOT NULL CHECK IN ('image/png','image/jpeg')` | Formato após re-codificação limpa sem EXIF |
| `sanitized_size_bytes` | `BIGINT` | `NOT NULL CHECK (sanitized_size_bytes > 0 AND sanitized_size_bytes <= 10485760)` | Tamanho em bytes do arquivo sanitizado (`<= 10 MB`) |
| `image_width` | `INTEGER` | `NOT NULL CHECK (image_width BETWEEN 100 AND 2048)` | Largura final após validação anti-bomb e normalização |
| `image_height` | `INTEGER` | `NOT NULL CHECK (image_height BETWEEN 100 AND 2048)` | Altura final após validação anti-bomb e normalização |
| `market_hint` | `VARCHAR(16)` | `NOT NULL DEFAULT 'AUTO' CHECK IN ('AUTO','CRYPTO','STOCK')` | Dica opcional de mercado |
| `detected_symbol` | `VARCHAR(32)` | `NULL` | Ativo identificado visualmente na imagem (quando legível) |
| `detected_timeframe` | `VARCHAR(24)` | `NULL` | Tempo gráfico observado (ex.: `1D`, `4H`, `15m`) |
| `price_scale_detected` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Indica se o eixo numérico de preços estava legível |
| `predominant_trend` | `VARCHAR(32)` | `NULL CHECK IN ('BULLISH','BEARISH','SIDEWAYS','INCONCLUSIVE')` | Tendência predominante observada |
| `observed_patterns` | `JSONB` | `NOT NULL DEFAULT '[]'::jsonb` | Lista estruturada de padrões/estruturas visíveis (`[{name, description, confidenceLabel}]`) |
| `support_regions` | `JSONB` | `NOT NULL DEFAULT '[]'::jsonb` | Regiões de suporte (`[{priceLow:"...", priceHigh:"...", note:"..."}]` — strings decimais exatas para `BigDecimal`, vazio se sem escala!) |
| `resistance_regions` | `JSONB` | `NOT NULL DEFAULT '[]'::jsonb` | Regiões de resistência (mesmo contrato decimal exato) |
| `technical_summary` | `TEXT` | `NULL` | Síntese textual objetiva em PT-BR (sanitizada e validada contra linguagem consultiva) |
| `partial_scale_notice` | `VARCHAR(400)` | `NULL` | Aviso transparente quando `price_scale_detected = FALSE` (`COMPLETED_PARTIAL_NO_SCALE`) |
| `failure_code` | `VARCHAR(48)` | `NULL` | Código de rejeição/falha (`NOT_A_MARKET_CHART`, `IMAGE_UNREADABLE`, `AI_QUOTA_EXCEEDED`, `AI_PROVIDER_UNAVAILABLE`) |
| `failure_guidance` | `VARCHAR(500)` | `NULL` | Orientação prática em PT-BR para nova captura ou nova tentativa |
| `non_advisory_disclaimer` | `TEXT` | `NOT NULL` | Aviso obrigatório e inseparável de caráter estritamente informativo (`FR-017`, Gate G8) |
| `ai_provider_used` | `VARCHAR(32)` | `NULL` | `GEMINI_FREE` ou `OLLAMA_LOCAL` |
| `ai_model_used` | `VARCHAR(80)` | `NULL` | Ex.: `gemini-2.5-flash` ou `qwen2.5vl:7b` |
| `processing_duration_ms` | `INTEGER` | `NULL CHECK (processing_duration_ms >= 0)` | Latência de inferência para observabilidade do `SC-006` (`<= 15s`) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Data/hora da análise em UTC |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Última atualização (inclui retries) em UTC |

Índices: `idx_pl_deep_chart_owner_created (owner_id, created_at DESC)` + `ENABLE/FORCE ROW LEVEL SECURITY` (`owner_isolation`).

---

## 5. Máquina de Estados de Validação e Processamento do `Deep Chart`

```text
[Arquivo Multipart Recebido]
       │
       ├──► (> 10 MB) ────────────────────────────► HTTP 413 PAYLOAD_TOO_LARGE (não persiste)
       ├──► (SVG/HTML/PDF/Magic Bytes ≠ Tika) ───► HTTP 415 UNSUPPORTED_MEDIA_TYPE (não persiste)
       ├──► (> 16 MP ou < 100×100 ou corrompido) ► HTTP 422 INVALID_IMAGE_CONTENT (não persiste)
       │
       ▼ (Estágios 1–4 OK: Re-codificado sem EXIF + Salvo em storage isolado com UUID)
[PROCESSING] ──► (Chamada fora de @Transactional via AiAnalysisPort)
       │
       ├──► (Gráfico legível + eixo numérico OK) ────────► [COMPLETED] (HTTP 201)
       ├──► (Gráfico legível + eixo numérico ausente) ───► [COMPLETED_PARTIAL_NO_SCALE] (HTTP 201)
       ├──► (Foto comum / documento não-gráfico) ────────► [REJECTED_NOT_CHART] (HTTP 422, imagem removida)
       ├──► (Captura excessivamente borrada/cortada) ────► [REJECTED_UNREADABLE] (HTTP 422, imagem removida)
       └──► (Cota gratuita Gemini / Ollama indisponível) ► [FAILED_AI_QUOTA / FAILED_PROVIDER] (HTTP 503)
                                                               │ (mantém imagem sanitizada para pré-visualização)
                                                               ▼ POST /api/v1/deep-chart/analyses/{id}/retry
                                                           [PROCESSING] ──► [COMPLETED | COMPLETED_PARTIAL_NO_SCALE | ...]
```

**Regras Transacionais (Princípio V / Gate G6)**:
- A transação de banco **NUNCA** engloba a inferência de IA (`AiAnalysisPort`):
  1. Transação curta 1: após Estágios 1–4 de validação/re-codificação e escrita segura em disco, persiste o registro inicial `PROCESSING`.
  2. Fora de transação: invoca `AiAnalysisPort.analyzeChartImage(...)` protegido por `Resilience4j` (`TimeLimiter 30s`, `CircuitBreaker`).
  3. Transação curta 2: atualiza o registro para o estado terminal (`COMPLETED`, `COMPLETED_PARTIAL_NO_SCALE`, `FAILED_AI_QUOTA`) ou remove o registro e o arquivo temporário nos casos de rejeição semântica (`REJECTED_NOT_CHART`, `REJECTED_UNREADABLE`) retornando `ProblemDetail` `422` orientativo sem poluir o histórico válido do usuário (`FR-018`, `FR-019`).
