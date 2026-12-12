# Implementation Plan: Radar Cripto — Triagem Técnica Multi-Indicadores

**Branch**: `002-radar-cripto` | **Date**: 2026-11-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/002-radar-cripto/spec.md`

## Summary

O módulo **Radar Cripto (`002`)** entrega a suíte completa de triagem técnica multi-indicadores sobre as **Top 250 criptomoedas por capitalização de mercado** (incluindo stablecoins preservadas como sinal heurístico *risk-off*), operando integralmente sobre **fontes públicas 100% gratuitas** com degradação graciosa (*stale-while-revalidate*). A solução é estruturada como o módulo Spring Modulith `com.cryptostocks.radar` em Arquitetura Hexagonal pura (`Java 25 LTS` + `Spring Boot 4.1.3` + `Spring Modulith 2.1.2` + `PostgreSQL 18 / TimescaleDB 2.31.2`), concentrando de forma proprietária e centralizada a ingestão Top 250 Cripto (cotações spot a cada 60s, ciclo de cálculo técnico determinístico em `BigDecimal` + `Ta4j 0.29.0 DecimalNum` a cada 5 min e cabeçalho macro de 4 indicadores a cada 15 min) para alimentar o próprio Radar e servir `001 Portfólio`, `003 Monitor`, `005 Bubble` e `006 Análise Técnica` sem chamadas HTTP duplicadas. No frontend (`React 19.3.1` + `TypeScript 7.0.2 strict` + `Vite 8.4.0` + `Tailwind 4.3.5` + `TanStack Table 8.21.3` + `TanStack Query 5.108.4` + `TradingView Lightweight Charts 5.3.0`), entrega o cabeçalho macro persistente, todas as 11 visões tabulares dedicadas (`BTC x ALT`, `Performance`, `Tendências`, `RSI`, `Estocástico`, `Supertrend`, `Volume de Atenção`, `MACD`, `Bollinger`, `SMA / EMA` e `Suportes e Resistências` via Pivot Points Clássicos diários), motor componível de filtros encadeados em lógica E (`AND`) à prova de SQL Injection, favoritos unificados com `001 Portfólio` e modal de gráfico inline em 1 clique preservando contexto integral.

## Technical Context

**Language/Version**: Backend **Java 25 LTS** (Eclipse Temurin `25.x`, Virtual Threads habilitadas, Generational ZGC) + Frontend **TypeScript `7.0.2`** (`strict: true`, zero `any`) sobre **React `19.3.1`**

**Primary Dependencies**:
- **Backend**: Spring Boot `4.1.3` (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jackson 3 `tools.jackson.*` com `WRITE_BIGDECIMAL_AS_PLAIN`, `RestClient`), Spring Modulith `2.1.2` (`spring-modulith-starter-core`, `spring-modulith-starter-jpa`), Flyway `13.13.0` (`spring-boot-starter-flyway` + `flyway-database-postgresql`), Ta4j `0.29.0` (`ta4j-core` exclusivamente com `DecimalNumFactory`), Resilience4j `2.4.0` (`circuitbreaker`, `ratelimiter`, `timelimiter`), Bucket4j `8.22.0` (`bucket4j_jdk17-core`), Caffeine `3.3.1` via Spring Cache (Redis-ready), Jakarta Bean Validation, OWASP Java HTML Sanitizer `20261110.1`.
- **Frontend**: React `19.3.1`, React Router `8.5.3`, Vite `8.4.0` (Rolldown), Tailwind CSS `4.3.5` (`@tailwindcss/vite`), `@tanstack/react-table@8.21.3`, `@tanstack/react-query@5.108.4`, `lightweight-charts@5.3.0` (API v5 `addSeries`).

**Storage**: **PostgreSQL `18` + TimescaleDB `2.31.2`** (`timescale/timescaledb:2.31.2-pg18`), tabelas exclusivas do módulo com prefixo `rd_*` versionadas na faixa Flyway primária **`V020`–`V029`** (atualmente `V020`–`V024` utilizadas e `5` slots livres `V025`–`V029`; política oficial pós-faixa: esgotado o bloco primário `V020`–`V029`, migrações futuras DEVEM usar sub-versões Flyway `V029_1__...`, `V029_2__...` e jamais invadir a faixa de outro módulo), `ddl-auto=validate`, `open-in-view=false`; hipertabelas TimescaleDB `rd_ohlcv_candle` (`1h`/`4h`/`1d`/`1w` + cache `30m`), `rd_indicator_history` e `rd_macro_indicator_history`; colunas estritamente `NUMERIC(20,8)` / `NUMERIC(28,8)` / `NUMERIC(12,4)` / `NUMERIC(8,4)` e `TIMESTAMPTZ` UTC; cache L1 Caffeine com promoção transparente para L2 Redis. Favoritos cripto unificados delegados ao kernel `shared` (`sh_user_favorites` com `owner_id` + RLS).

**Testing**: JUnit 5 + AssertJ (testes unitários determinísticos em `BigDecimal`), Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18` + Flyway real), Spring Security Test + `MockMvc` (headers OWASP, RFC 9457, SQLi whitelist, Bucket4j `429`), `spring-modulith-starter-test` (`ApplicationModules.verify()`) + ArchUnit `1.5.1`, Vitest `5.1.2` + `@testing-library/react` + `tsc --noEmit`, OWASP Dependency-Check `13.0.0` + CycloneDX SBOM + `npm audit`.

**Target Platform**: Aplicação Web SPA responsiva (Desktop e Mobile retrato/paisagem sem rolagem horizontal indesejada) servida por monólito modular Spring Boot em contêiner Linux (Docker Compose local e nuvem).

**Project Type**: Aplicação web monorepo (`backend/` Monólito Modular Spring Modulith + `frontend/` SPA React/TS).

**Performance Goals**:
- `95%` das consultas de filtragem encadeada AND, ordenação (`NULLS LAST`) e paginação sobre as Top 250 criptomoedas respondidas em **`< 2s` ponta a ponta** (`< 50 ms` p95 no backend com cache Caffeine / tabela quente de 250 linhas indexadas) (`SC-007`).
- Abertura do modal de gráfico inline e troca de timeframe (`30m`/`1h`/`4h`/`1d`/`1w`) em `< 1s` p95 (`SC-002`).
- Execução completa do ciclo de cálculo técnico de 5 minutos para as 250 criptomoedas em `< 15s` utilizando Virtual Threads.

**Constraints**:
- **100% Fontes Gratuitas**: Binance Public Data `< 3%` da cota (`~2,01%–2,18%`, `~121–131 wt/min` de `6.000`); orçamento unificado **CoinGecko Demo API** da plataforma (`10.000 req/mês`): `002 radar` = `7.200 req/mês` (`72,0%`) + `007 platform` (`/api/v3/search/trending` em cadência de `60 min`) = `720 req/mês` (`7,2%`) → **Total nominal da plataforma = `7.920 req/mês` (`79,2% < 80%`)**, com `2.080 req/mês` (`20,8%`) de folga (*headroom*) e guardrail de teto de retentativas Resilience4j + *backoff* adaptativo mantendo o consumo real seguro em `< 80%` inclusive com retries (auto-escalonável em modo sem chave); Alternative.me; Yahoo Finance v8 + fallbacks `PAXGUSDT` e FRED `DTWEXBGS`.
- **Zero `double`/`float`** em todo o módulo (`BigDecimal` + `NUMERIC` obrigatório — NON-NEGOTIABLE).
- **Zero recomendações de investimento / 100% não-custodial** (NON-NEGOTIABLE).
- **Acesso aberto sem login na Fase 1**, mantendo `owner_id` + PostgreSQL RLS prontos para Fase 2 via `OwnerContextPort` nos favoritos unificados e moeda preferencial (`USD` padrão).

**Scale/Scope**: Universo contínuo 24/7 das **Top 250 criptomoedas** (incluindo stablecoins `USDT`, `USDC`, `PYUSD`), 4 indicadores macro (15 min), 11 visões tabulares dedicadas (5 min), 5 timeframes no gráfico inline, paginação/lotes 50–100 itens, publicação de eventos/portas públicas para 4 módulos consumidores (`001`, `003`, `005`, `006`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Design (Antes da Fase 0)

| Gate | Princípio | Status Pré-Design | Avaliação e Diretrizes Vinculantes |
|---|---|---|---|
| **G1** | I — Spring Modulith & Hexagonal | **PASS** | Módulo exclusivo `com.cryptostocks.radar` segregado em `api`, `domain`, `application`, `adapter`; proibição de imports de framework em `domain` e de `JOIN`/FK entre módulos; verificação obrigatória via `ApplicationModules.verify()` e ArchUnit. |
| **G2** | II — Precisão Financeira, Temporal e PostgreSQL/Flyway | **PASS** | Proibição total de `double`/`float`; uso obrigatório de `BigDecimal` (`MathContext(20, HALF_EVEN)`) + Ta4j `DecimalNum`; `NUMERIC(20,8)`/`NUMERIC(28,8)` e `TIMESTAMPTZ` UTC; scripts Flyway exclusivos `V020`–`V029`; cache Caffeine via Spring Cache pronto para Redis. |
| **G3** | III — Fronteira `owner_id` e Prontidão para Login | **PASS** | Tabelas `rd_*` são dados globais de mercado; favoritos unificados (`FR-007`) e preferência de moeda (`USD`) delegam via `OwnerContextPort` para tabelas com `owner_id UUID NOT NULL` + PostgreSQL `FORCE ROW LEVEL SECURITY` sem tela de login na Fase 1. |
| **G4** | III — Hardening OWASP ASVS L2 & Segurança de I/O | **PASS** | Spring Security 7 sempre ativo, CSP/nosniff/DENY/Referrer/Permissions/HSTS, CORS allowlist, Actuator restrito (`health` sem detalhes), DTOs `record` + `@Valid`, whitelist estrita em filtros/ordenação anti-SQLi, anti-SSRF (`SafeHttpClientPort`), Bucket4j e RFC 9457 `ProblemDetail`. |
| **G5** | IV — Fontes 100% Gratuitas, Reuso e Degradação Graciosa | **PASS** | Apenas fontes públicas gratuitas (Binance Public, CoinGecko Demo, Alternative.me, Yahoo/PAXGUSDT/FRED); ingestão centralizada em `radar` reusada por `001`/`003`/`005`/`006`; Resilience4j + *stale-while-revalidate* com isolamento por indicador macro. |
| **G6** | V — Engenharia Java/Spring, React/TS e OpenAPI 3.1 | **PASS** | Java 25 `record`/`sealed interface`, injeção por construtor, `@Transactional(readOnly = true)` em consultas, controllers enxutos; React `19.3.1` + TS `7.0.2` `strict`, contratos OpenAPI `3.1`, zero `dangerouslySetInnerHTML`, cancelamento de requisições concorrentes e responsividade Desktop/Mobile. |
| **G7** | V — Pirâmide de Testes e Supply Chain | **PASS** | Planejados testes unitários de domínio (`BigDecimal` e regras determinísticas), Testcontainers PG18/TimescaleDB + Flyway, `MockMvc` de contrato/segurança/SQLi, Modulith/ArchUnit, Vitest/`tsc` e OWASP Dependency-Check/SBOM. |
| **G8** | VI — Postura Informativa e Não-Custodial | **PASS** | Aviso explícito não-consultivo em todas as 11 telas, cabeçalho macro e gráfico inline; zero linguagem prescritiva de compra/venda; escopo 100% não-custodial sem credenciais de corretoras. |

### Reavaliação Pós-Design (Após Conclusão da Fase 1 — `research.md`, `data-model.md`, `contracts/*`, `quickstart.md`)

| Gate | Evidência Concreta nos Artefatos de Fase 1 | Status Pós-Design |
|---|---|---|
| **G1** | `contracts/modulith-api.md` define grafo estritamente acíclico (DAG): `com.cryptostocks.radar` declara `@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})` e expõe `@NamedInterface("api")` (`com.cryptostocks.radar.api/package-info.java`) com `RadarSnapshotQueryPort` (incl. `findInlineChartData`), `CryptoMarketDataPort`, `RadarCycleCompletedEvent` (incl. `stale`) e `RadarMacroUpdatedEvent`, consumindo exclusivamente portas canônicas de `shared` (`OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `SafeHttpClientPort`, `AssetDirectoryPort`, `TextSanitizerPort`) sem dependência sobre `001 portfolio` ou `007 platform`. `Ta4j` fica isolado em `adapter/out/indicator`, mantendo `radar/domain` 100% JDK puro (`java.*`). | **PASS** |
| **G2** | `data-model.md` detalha `V020`–`V024` (`V025`–`V029` reservados — 5 slots livres; política pós-faixa obrigatória via sub-versões Flyway `V029_1__...`, `V029_2__...` sem jamais invadir faixas de outros módulos) com `rd_asset`, `rd_cycle_execution`, hipertabelas `rd_ohlcv_candle` / `rd_indicator_history` / `rd_macro_indicator_history`, `rd_macro_indicator` e `rd_asset_snapshot` usando exclusivamente `NUMERIC` e `TIMESTAMPTZ` UTC; `contracts/openapi.yaml` serializa decimais via `DecimalString` (`format: decimal`, `pattern: '^-?\d+(\.\d+)?$'`, `WRITE_BIGDECIMAL_AS_PLAIN`); `research.md` comprova invariante `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3` e precisão adaptativa (`2..8` casas). | **PASS** |
| **G3** | `data-model.md` e `contracts/modulith-api.md` comprovam que dados de mercado `rd_*` são globais e 100% dos acessos a favoritos (`/api/v1/radar/favorites*` e `favoritesOnly=true`) e moeda preferencial transitam por `OwnerContextPort` → `sh_user_favorites` (`owner_id` + RLS), pronto para JWT na Fase 2 (`components.securitySchemes.bearerAuth`) sem alteração de schema. | **PASS** |
| **G4** | `research.md` Seção 3 e `contracts/openapi.yaml` definem AST com whitelist estrita por visão (`sealed interface RadarFilterField`), `@Valid` (`max 20` condições, `page`/`size`/`sort` canônicos, regex em `symbol` e `search`), JPA Criteria parametrizada + `NULLS LAST`, `ProblemDetail` RFC 9457 canônico (9 propriedades + `additionalProperties: true`) sem stack traces, `SafeHttpClientPort` anti-SSRF sem redirects e cenários de teste anti-SQLi em `quickstart.md`. | **PASS** |
| **G5** | `research.md` Seção 1 comprova matematicamente consumo de **`2,01%–2,18%` (< 3%)** da cota Binance e orçamento consolidado CoinGecko Demo da plataforma em **`7.920 / 10.000 req/mês` (`79,2% < 80%`)** (`7.200 req/mês` [`72,0%`] de `002 radar` + `720 req/mês` [`7,2%`] de `007 platform` em cadência de `60 min`, deixando `2.080 req/mês` [`20,8%`] de folga sob teto de retries Resilience4j + backoff adaptativo mantendo o consumo real `< 80%`), com fallback keyless de 30 min, `PAXGUSDT`/FRED para macro, Resilience4j isolado por provedor, *stale-while-revalidate* por indicador (`FR-002`) e zero polling duplicado para `001`, `003`, `005` e `006`. | **PASS** |
| **G6** | `contracts/openapi.yaml` (OpenAPI `3.1.0`, `security: []`, `bearerAuth`, `page`/`size`/`sort`) cobre integralmente `/macro`, `/metadata`, todas as 11 visões `/query`, `/assets/{symbol}/inline-chart` e `/favorites`; `research.md` Seção 6 exige Lightweight Charts `5.3.0` API v5 (`addSeries`), `AbortController` no TanStack Query, preservação de página/filtros/ordenação ao fechar modal (`ESC`) e rótulos acessíveis em todos os crachás. | **PASS** |
| **G7** | `quickstart.md` especifica comandos executáveis e cenários determinísticos cobrindo `US1`–`US5`, fronteiras exatas de `RSI` (`30`/`70`), empate de `Supertrend`, `Volume de Atenção >= 2×`, `MACD` com stablecoins, `Pivot Points`, histórico curto (`—` + `NULLS LAST`), testes anti-SQLi/Bucket4j, Testcontainers TimescaleDB, `ApplicationModules.verify()`, ArchUnit, Vitest e OWASP Dependency-Check/SBOM. | **PASS** |
| **G8** | `contracts/openapi.yaml` inclui `nonAdvisoryNotice` obrigatório no cabeçalho macro, em todas as 11 visões e no gráfico inline; nenhuma rota, campo ou rótulo emite recomendações imperativas de compra/venda; zero custódia ou chaves de corretoras. | **PASS** |

## Project Structure

### Documentation (this feature)

```text
specs/002-radar-cripto/
├── plan.md                      # Este plano (/speckit-plan)
├── research.md                  # Decisões técnicas Fase 0 (fontes gratuitas, fórmulas BigDecimal, anti-SQLi, resiliência)
├── data-model.md                # Esquema PostgreSQL 18 + TimescaleDB (rd_*), Flyway V020–V029 e invariantes
├── quickstart.md                # Guia executável de validação ponta a ponta (US1–US5, segurança e arquitetura)
├── contracts/
│   ├── openapi.yaml             # Contrato REST OpenAPI 3.1 (/api/v1/radar/**)
│   └── modulith-api.md          # Portas públicas e eventos Spring Modulith (com.cryptostocks.radar.api)
└── tasks.md                     # Gerado posteriormente pelo comando /speckit-tasks
```

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/radar/
    │   │   ├── package-info.java                            # @ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})
    │   │   ├── api/                                         # Contratos públicos Spring Modulith (records + portas leitura + eventos)
    │   │   │   ├── package-info.java                        # @NamedInterface("api") — permite allowedDependencies = {"radar :: api"} em 001/003/005/006
    │   │   │   ├── CryptoMarketDataPort.java
    │   │   │   ├── RadarSnapshotQueryPort.java
    │   │   │   ├── RadarCycleCompletedEvent.java
    │   │   │   ├── RadarMacroUpdatedEvent.java
    │   │   │   ├── MacroIndicatorKey.java
    │   │   │   ├── RadarAssetSnapshotView.java
    │   │   │   ├── RadarInlineChartView.java
    │   │   │   ├── RadarMacroSummaryView.java
    │   │   │   ├── RadarMacroIndicatorView.java
    │   │   │   ├── CryptoQuoteView.java
    │   │   │   ├── CryptoAssetSummaryView.java
    │   │   │   ├── OhlcvCandleView.java
    │   │   │   ├── RadarTimeframe.java
    │   │   │   └── RadarFreshnessStatus.java
    │   │   ├── domain/                                      # Java 25 PURO (ZERO Spring, JPA, HTTP, Jackson ou Ta4j)
    │   │   │   ├── model/                                   # RadarAsset, OhlcvCandle, MacroIndicator, AssetTechnicalSnapshot, ClassicPivotLevels, FilterAst
    │   │   │   ├── enums/                                   # RadarViewKey, TrendLevel, OscillatorZone, SupertrendDirection, RelativePosition, SignedDirection, FilterOperator
    │   │   │   ├── filter/                                  # sealed interface RadarFilterField + 11 enums whitelist + RadarFilterValidator + ContradictionDetector
    │   │   │   └── service/                                 # RsiZoneClassifier, StochasticCalculator, SupertrendDirectionResolver, AttentionVolumeCalculator, ClassicPivotPointsCalculator, BollingerPositionClassifier, MovingAverageAlignmentCalculator, BtcRelativeStrengthCalculator, TrendMatrixClassifier, AdaptiveDecimalPrecisionPolicy
    │   │   ├── application/
    │   │   │   ├── port/
    │   │   │   │   ├── in/                                  # QueryRadarViewUseCase, GetMacroHeaderUseCase, GetInlineChartUseCase, ManageRadarFavoritesUseCase, RunRadarCycleUseCase, RunMacroRefreshUseCase
    │   │   │   │   └── out/                                 # RadarSnapshotRepositoryPort, OhlcvRepositoryPort, MacroIndicatorRepositoryPort, TechnicalSeriesPort, BinanceMarketPort, CoinGeckoMarketPort, MacroDataSourcePort (portas transversais consumidas diretamente de com.cryptostocks.shared.port.*)
    │   │   │   └── service/                                 # Serviços @Transactional (readOnly = true nas consultas) + implementação das portas de entrada e de radar.api (injetando diretamente OwnerContextPort, FavoritePort, CurrencyPreferencePort, FxRatePort, AssetDirectoryPort, TextSanitizerPort)
    │   │   └── adapter/
    │   │       ├── in/
    │   │       │   ├── web/                                 # RadarMacroController, RadarScreeningController (11 endpoints /query), RadarInlineChartController, RadarFavoritesController, RadarMetadataController + DTOs record (@Valid)
    │   │       │   ├── scheduler/                           # SpotQuote60sScheduler, RadarCycle5mScheduler, MacroRefresh15mScheduler, OhlcvStaggeredReconcilerScheduler
    │   │       │   └── event/                               # FavoriteCacheInvalidationListener (@ApplicationModuleListener para com.cryptostocks.shared.event.FavoriteToggledEvent)
    │   │       └── out/
    │   │           ├── persistence/                         # Entidades JPA rd_*, Spring Data repos, JPA Criteria Specifications (NULLS LAST), mappers
    │   │           ├── indicator/                           # Ta4jDecimalIndicatorAdapter (Ta4j 0.29.0 DecimalNumFactory)
    │   │           └── marketdata/                          # BinancePublicAdapter, CoinGeckoDemoAdapter, AlternativeMeAdapter, YahooMacroAdapter, FredMacroAdapter (Resilience4j + com.cryptostocks.shared.port.SafeHttpClientPort)
    │   └── resources/db/migration/
    │       ├── V020__radar_create_assets_and_cycles.sql
    │       ├── V021__radar_create_ohlcv_hypertable.sql
    │       ├── V022__radar_create_macro_indicators.sql
    │       ├── V023__radar_create_asset_snapshots.sql
    │       └── V024__radar_create_indicator_history_hypertable.sql  # V025–V029 livres (5 slots); pós-V029 obrigatório usar sub-versões V029_1__..., V029_2__...
    └── test/java/com/cryptostocks/radar/
        ├── domain/                                          # Testes unitários determinísticos BigDecimal (RSI, Stoch, Supertrend, Attention Volume, Pivots, Filter Whitelist)
        ├── adapter/in/web/                                  # MockMvc contrato REST, headers OWASP, RFC 9457, SQLi whitelist, Bucket4j 429
        ├── adapter/out/persistence/                         # Testcontainers PG18 + TimescaleDB + Flyway V020–V024 + NULLS LAST
        ├── adapter/out/marketdata/                          # WireMock degradação graciosa, rate limit Retry-After, isolamento macro
        └── ModulithEventIntegrationTest.java                # Publicação transacional RadarCycleCompletedEvent via Outbox

frontend/
├── src/shared/components/
│   └── QuickChartModal.tsx                                  # Modal gráfico inline canônico compartilhado (002 Radar + 003 Monitor, Lightweight Charts 5.3 addSeries, preserva priceDecimalPlaces e rsiMa, ESC)
└── src/features/radar/
    ├── api/                                                 # Cliente tipado derivado de contracts/openapi.yaml + TanStack Query hooks (AbortSignal)
    ├── components/
    │   ├── IndicadoresLayout.tsx                            # Shell unificado "Indicadores" (MacroHeaderBar + toolbar Selecione uma crypto / ★ / Filtro / Tela cheia + 13 sub-abas tabs-sliding: Monitor [003] + 12 Radar [002] via <Outlet />)
    │   ├── MacroHeaderBar.tsx                               # 4 indicadores persistentes + badges STALE/UNAVAILABLE isolados
    │   ├── RadarViewTabs.tsx                                # Barra horizontal rolável tabs-sliding das 13 sub-abas em 1 clique
    │   ├── ChainedFilterBuilder.tsx                         # Motor filtro do filtro (AND), chips ativos, Aplicar e Limpar em 1 clique
    │   ├── RadarDataTable.tsx                               # TanStack Table 8.21: ordenação, paginação/lotes, Rank, Favorito, ação gráfico inline
    │   ├── TechnicalBadges.tsx                              # Crachás acessíveis (cor + texto) para RSI, Stoch, Tendências, Supertrend, MACD, Bollinger
    │   ├── PivotLevelCopyCell.tsx                           # Formatação decimal adaptativa + cópia em 1 clique para S1–S3 / R1–R3
    │   └── RadarEmptyState.tsx                              # Estados vazios: filtro contraditório/sem match e lista de Favoritos vazia
    ├── pages/
    │   ├── RadarLayoutPage.tsx                              # Wrapper de rota para IndicadoresLayout (compatibilidade /radar/* + NonAdvisoryNotice)
    │   └── views/                                           # 12 sub-abas técnicas sobre 11 endpoints /query (BtcAlt, Performance, Trends, Rsi, Stochastic, Supertrend, AttentionVolume, Macd, Bollinger, Sma [MovingAveragesView maType=SMA], Ema [MovingAveragesView maType=EMA], SupportResistance)
    ├── state/                                               # Contexto de preservação de estado por viewKey + limpeza automática de filtros incompatíveis
    └── __tests__/                                           # Testes Vitest + Testing Library (filtros AND, fronteiras RSI, preservação de modal, estados vazios)
```

**Structure Decision**: Adotou-se a estrutura monorepo canônica da plataforma (`backend/` Monólito Modular Spring Modulith em Arquitetura Hexagonal + `frontend/` SPA React/TypeScript feature-based), confinando integralmente a Feature `002` ao módulo `com.cryptostocks.radar` (`@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})`), à faixa Flyway primária `V020`–`V029` (prefixo `rd_*`; `V020`–`V024` atualmente utilizadas, 5 slots livres `V025`–`V029`, e política obrigatória de evolução pós-faixa via sub-versões Flyway `V029_1__...`, `V029_2__...` sem jamais cruzar para a faixa de outro módulo), ao namespace REST `/api/v1/radar/**` e ao diretório `frontend/src/features/radar/`. A decisão preserva zero colisão com os outros 6 módulos de domínio, isola `Ta4j` no adaptador de saída para manter `domain` 100% Java puro e garante um grafo Spring Modulith estritamente acíclico ao consumir diretamente as portas canônicas do kernel aberto `com.cryptostocks.shared.port.*` (`OwnerContextPort`, `FavoritePort`, `CurrencyPreferencePort`, `FxRatePort`, `SafeHttpClientPort`, `AssetDirectoryPort`, `TextSanitizerPort`).

## Complexity Tracking

Nenhuma violação constitucional ou desvio técnico exigiu registro de exceção: todos os 8 portões de conformidade (`G1`–`G8`) foram aprovados integralmente na pré-avaliação e na reavaliação pós-design.
