# Implementation Plan: Inteligência de Ações Americanas (Stocks Suite)

**Branch**: `004-stocks-inteligencia` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/004-stocks-inteligencia/spec.md`

## Summary

Entregar o módulo `com.cryptostocks.stocks` do Monólito Modular Spring Modulith e a feature React `frontend/src/features/stocks/`, cobrindo integralmente todas as **13 subvisões** de inteligência de ações americanas (`Overview`, `Mercado`, `Detalhe da Ação`, `Balanço`, `Notícias`, `Insiders`, `Fundos`, `ETFs`, `Dividendos`, `Comparar`, `Calendário Econômico EUA`, `Aceleração` e `Relatórios`) em postura estritamente informacional e não-consultiva.

A arquitetura técnica opera 100% sobre fontes públicas gratuitas (Yahoo Finance batch, SEC EDGAR XBRL/Form 4/13F-HR/N-PORT/8-K a `<= 5 req/s`, Finnhub `60 req/min`, Nasdaq Public Calendar, FRED `120 req/min` e `FxRatePort` do `shared`), com cadência escalonada em 4 camadas (`15 min` pregão, `diária`, `trimestral 13F` e `2×/dia útil` nos Relatórios), cadeia automatizada de failover Resilience4j para respostas `403`/`429` do Yahoo Finance (`cookie+crumb`) e `api.nasdaq.com` (redirecionando para Finnhub Free + SEC EDGAR + FRED + PostgreSQL/Caffeine *stale-while-revalidate* com `stale: true` e `lastValidAsOfUtc` isolado em `st_subview_freshness`), fronteira estrita de notícias corporativas EUA (`st_stock_news` via Finnhub `/company-news` + SEC 8-K, zero duplicação de RSS macro/cripto com `007`), `st_us_market_holiday` como Fonte Única da Verdade de feriados NYSE/Nasdaq consumida por `005`/`006`, síntese narrativa em PT-BR via `AiAnalysisPort` (`Spring AI 2.0.2`: Gemini Free / Ollama Local) com fallback automático determinístico estruturado, precisão financeira estrita (`BigDecimal` + PostgreSQL `NUMERIC(20,8)`/`NUMERIC(28,8)` + hipertabela TimescaleDB de 5 anos `st_stock_ohlcv_daily`), e reuso centralizado via `StocksQuotePort` e `UsStocksMarketDataPort` para `001 Portfolio`, `005 Bubble` e `006 Análise Técnica` com zero chamadas externas duplicadas.

## Technical Context

**Language/Version**: Java 25 LTS (Eclipse Temurin `25.x`, Virtual Threads habilitadas) no backend; TypeScript `7.0.2` (`strict: true`, zero `any`) + React `19.3.1` no frontend.

**Primary Dependencies**:
- Backend: Spring Boot `4.1.3` (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jackson 3 `tools.jackson.*`, `RestClient`), Spring Modulith `2.1.2`, Spring AI `2.0.2` (consumido via `shared` `AiAnalysisPort`: `spring-ai-starter-model-google-genai` e `spring-ai-starter-model-ollama`), `spring-boot-starter-flyway` + Flyway `13.13.0`, Caffeine `3.3.1` (Spring Cache Redis-ready), Resilience4j `2.4.0`, Bucket4j `8.22.0`, Ta4j `0.29.0` (`DecimalNum` com `MathContext(20, HALF_EVEN)` isolado em adaptador de indicadores), OWASP Java HTML Sanitizer `20261110.1`.
- Frontend: React `19.3.1`, React Router `8.5.3`, Vite `8.4.0`, Tailwind CSS `4.3.5` (`@tailwindcss/vite`), TanStack Query `5.108.4`, TanStack Table `8.21.3`, TradingView Lightweight Charts `5.3.0` (`addSeries(LineSeries/CandlestickSeries, ...)`).

**Storage**: PostgreSQL `18` + TimescaleDB `2.31.2` (`timescale/timescaledb:2.31.2-pg18`), bloco exclusivo Flyway `V040`–`V049` com **7 migrações iniciais consolidadas (`V040`–`V046`)** e **3 slots livres reservados (`V047`–`V049`)** (política pós-faixa: após `V049`, utilizar sub-versionamento Flyway `V049_1__...`, `V049_2__...` sem nunca invadir outro módulo), tabelas exclusivas prefixadas `st_*` (`st_stock_ohlcv_daily` como hipertabela TimescaleDB com retenção de 6 anos e compressão após 180 dias), `ddl-auto=validate`, `open-in-view=false`; Cache L1 Caffeine via `CacheManager` pronto para Redis.

**Testing**: JUnit 5 + AssertJ (unitários puros de domínio `BigDecimal`), Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18` + Flyway real), MockMvc + Spring Security Test (headers OWASP, Bucket4j `429`, RFC 9457, SQLi/XSS/SSRF/XXE), Spring Modulith `ApplicationModules.verify()` + ArchUnit `1.5.1`, Frontend `tsc --noEmit` + Vitest `5.1.2` + Testing Library, OWASP Dependency-Check `13.0.0` + CycloneDX SBOM.

**Target Platform**: Aplicação Web responsiva (Desktop e Mobile) servida em container Linux (Docker Compose / nuvem Linux) com execução local completa em Windows/Linux/macOS.

**Project Type**: Web application (monorepo modular: Monólito Modular Spring Boot/Modulith em `backend/` + SPA React/TS em `frontend/`).

**Performance Goals**: Tempo de resposta p95 `< 200 ms` nas 13 subvisões servidas de PostgreSQL/Caffeine; abertura do `Overview` + drill-down setorial em `< 30 s` (`SC-001`), triagem em `Mercado` em `< 45 s` (`SC-003`) e `Comparar` 3 ações em `< 60 s` (`SC-005`); ciclo de atualização de 15 min das Top 200 concluído em `< 15 s` em background.

**Constraints**:
- 100% fontes públicas/gratuitas ou execução local (zero assinaturas pagas), respeitando rigorosamente cotas (`SEC EDGAR <= 5 req/s`, `Finnhub <= 60 req/min`, `FRED <= 120 req/min`, `Yahoo ~1%` do teto aproximado).
- Zero `double`/`float`/`DOUBLE PRECISION`/`REAL` em qualquer valor financeiro, métrica ou percentual; armazenamento estrito em UTC (`Instant`/`TIMESTAMPTZ`) com exibição explícita em `America/Sao_Paulo` (BRT) e regras de pregão em `America/New_York`.
- Zero recomendações imperativas de compra/venda (postura estritamente informacional e não-custodial); fallback determinístico automático garantindo 100% de publicação de `Relatórios` em dias úteis (`SC-009`) e zero relatórios vazios em fins de semana/feriados.
- Limite estrito de `1..3` ações distintas em `Comparar`; isolamento de falhas por subvisão (`FR-035`).

**Scale/Scope**: 13 subvisões completas, 15 entidades de domínio (`st_*`), universo contínuo das Top 200 ações americanas + busca sob demanda rate-limited, ~30 ETFs amplos/temáticos, ~20 grandes gestores institucionais 13F, histórico diário de 5 anos (~250.000 linhas na hipertabela `st_stock_ohlcv_daily`), 2 relatórios automatizados por dia útil (~504 edições/ano) e reuso direto pelos módulos `001`, `005` e `006`.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Pesquisa (Antes da Fase 0)

| Portão | Critério Constitucional | Status Pré-Fase 0 | Evidência / Plano de Conformidade |
|---|---|---|---|
| **G1** | Fronteiras Modulares (`com.cryptostocks.stocks`) e Pureza Hexagonal | **PASS** | Módulo isolado 1-a-1 (`stocks`), camadas `api`, `domain` (Java puro), `application`, `adapter/{in,out}`; comunicação externa apenas via `stocks.api` e `shared.port`; validação obrigatória por `ApplicationModules.verify()` e `ArchUnit`. |
| **G2** | Precisão Financeira (`BigDecimal`/`NUMERIC`), UTC e Flyway/TimescaleDB | **PASS** | Proibição total de `double`/`float`; `NUMERIC(20,8)`/`NUMERIC(28,8)`/`NUMERIC(10,4)`; `Instant`/`TIMESTAMPTZ` UTC + `LocalDate`/`DATE`; 7 migrações iniciais `V040`–`V046` + 3 slots livres `V047`–`V049` (sub-versões `V049_1__...` pós-faixa) com `ddl-auto=validate`; hipertabela TimescaleDB para 5 anos; cache Caffeine via `CacheManager`. |
| **G3** | Fronteira de Titularidade (`owner_id`) e Prontidão para Login | **PASS** | Todas as tabelas `st_*` pertencem ao *global shared market read model* (zero dados pessoais persistidos em `stocks` na Fase 1); requisições propagam `OwnerContextPort` via `shared` mantendo total compatibilidade com JWT/OAuth2 + RLS na Fase 2 sem alteração de esquema ou domínio. |
| **G4** | Hardening OWASP ASVS L2, Zero JPA na API e Segurança de I/O | **PASS** | Spring Security 7 ativo + headers estritos + CORS allowlist + Actuator restrito; DTOs `record` `@Valid` (zero `@Entity` na borda); `ORDER BY` via parâmetro `sort=<campo>,<asc|desc>` com enum allowlist; OWASP HTML Sanitizer; anti-SSRF (`SafeHttpClientPort`, `Redirect.NEVER`); anti-XXE em SEC XML; Bucket4j em cold ticker lookup; RFC 9457 `ProblemDetail` canônico; segredos apenas via env. |
| **G5** | Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa | **PASS** | Exclusivamente SEC EDGAR, Yahoo batch, Finnhub free, Nasdaq public calendar, FRED e `shared` FX/AI; cadências 15m/diária/trimestral 13F/2× dia útil; Resilience4j Circuit Breaker com failover automático `403`/`429` (Yahoo/Nasdaq → Finnhub + SEC EDGAR + FRED + *stale-while-revalidate* isolado por subvisão em `st_subview_freshness`) + fallback determinístico PT-BR; zero duplicação RSS (`007`) ou feriados EUA (`005`); reuso centralizado para `001`/`005`/`006`. |
| **G6** | Engenharia Java/Spring Boot, Frontend React/TS e OpenAPI 3.1 | **PASS** | Java 25 (`record`, `sealed interface`, injeção por construtor, `@Transactional(readOnly = true)` em leituras, zero HTTP/IA dentro de transação); React 19.3 + TS 7 `strict` + Tailwind 4.3 + Lightweight Charts 5.3 sincronizado via `contracts/openapi.yaml` sem `dangerouslySetInnerHTML`, responsivo Desktop/Mobile. |
| **G7** | Pirâmide de Testes e Supply Chain | **PASS** | Unitários de domínio (`BigDecimal`, calendário NYSE, score 0–100, fallback), Testcontainers PG18/TimescaleDB + Flyway, MockMvc/Segurança (headers, Bucket4j `429`, SQLi, XXE/SSRF, failover `403`/`429`, RFC 9457), Modulith/ArchUnit, Frontend `tsc`/Vitest e OWASP Dependency-Check + CycloneDX SBOM. |
| **G8** | Postura Estritamente Informativa e Não-Custodial | **PASS** | Avisos não-consultivos obrigatórios em `Detalhe da Ação`, `Aceleração`, `Relatórios` e defasagem 13F em `Fundos`; `NarrativeGuardrailValidator` bloqueando recomendações imperativas e números inventados; escopo 100% somente leitura e não-custodial. |

### Reavaliação Pós-Design (Após Fase 1: `research.md`, `data-model.md`, `contracts/*`, `quickstart.md`)

| Portão | Verificação Pós-Fase 1 | Status Pós-Fase 1 | Artefatos Comprobatórios |
|---|---|---|---|
| **G1** | `stocks.domain` restrito a `java.*` (Ta4j isolado em `adapter/out/indicators`); `StocksQuotePort`, `UsStocksMarketDataPort` e eventos públicos isolados em `stocks.api`; `st_us_market_holiday` SoT para `005`/`006` e `st_stock_news` segregado de `007`; zero FK/JOIN cruzando fronteiras. | **PASS** | [contracts/modulith-api.md](contracts/modulith-api.md), [data-model.md](data-model.md) |
| **G2** | 100% das colunas financeiras em `NUMERIC(20,8)`/`NUMERIC(28,8)`/`NUMERIC(10,4)`; `st_stock_ohlcv_daily` particionada por `(ticker, bucket_time)` no TimescaleDB; 7 migrações consolidadas `V040`–`V046` com 3 slots livres `V047`–`V049` + política `V049_1__...`; `NULLS LAST` padronizado para `—`/`N/A`; UTC estrito + `America/New_York`/`America/Sao_Paulo` explícitos. | **PASS** | [data-model.md](data-model.md), [research.md](research.md) |
| **G3** | Confirmado que `stocks` não persiste dados privados do usuário na Fase 1 (`ComparisonSet` é stateless via query params); zero tabela pessoal sem `owner_id`; `security: []` + `bearerAuth` (JWT Fase 2) documentados no OpenAPI; prontidão preservada via `OwnerContextPort`. | **PASS** | [data-model.md](data-model.md), [contracts/openapi.yaml](contracts/openapi.yaml), [contracts/modulith-api.md](contracts/modulith-api.md) |
| **G4** | OpenAPI 3.1 sem entidades JPA, parâmetro padrão `sort=<campo>,<asc|desc>` validado por allowlist anti-SQLi, `external_url ~ '^https://'`, Bucket4j `429` + `Retry-After` documentado em `GET /api/v1/stocks/tickers/{ticker}` e `GET /api/v1/stocks/tickers/search`, `ProblemDetail` RFC 9457 canônico (9 campos + `additionalProperties: true`), SSRF allowlist e XXE desabilitado especificados. | **PASS** | [contracts/openapi.yaml](contracts/openapi.yaml), [research.md](research.md), [quickstart.md](quickstart.md) |
| **G5** | Orçamento quantitativo comprovado em todas as 13 subvisões (<= 1% Yahoo, <= 50% SEC 5 req/s, <= 25% Finnhub, <= 4% FRED); failover automatizado e testável para `403`/`429` em Yahoo/Nasdaq → Finnhub + SEC EDGAR + FRED + PostgreSQL/Caffeine *stale-while-revalidate* (`stale: true`, `lastValidAsOfUtc` em `st_subview_freshness`); fallback determinístico PT-BR; zero RSS duplicado com `007`; `001`/`005`/`006` consomem exclusivamente `stocks.api`. | **PASS** | [research.md](research.md), [contracts/modulith-api.md](contracts/modulith-api.md), [quickstart.md](quickstart.md) |
| **G6** | OpenAPI 3.1 completo com `servers: http://localhost:8080`, todos os 20 paths prefixados `/api/v1/stocks/...`, decimais exatos com `pattern: '^-?\d+(\.\d+)?$'` (zero `number`/`float`/`double`), `type: ["string", "null"]` nativo v3.1; Lightweight Charts 5.3 v5 API (`addSeries`); estrutura frontend modular e responsiva. | **PASS** | [contracts/openapi.yaml](contracts/openapi.yaml), [plan.md](plan.md) |
| **G7** | Cenários executáveis definidos para todos os 5 níveis da pirâmide de testes (domínio, Testcontainers PG18/TimescaleDB, MockMvc/OWASP/Bucket4j/XXE/failover `403`/`429`, Modulith/ArchUnit, Vitest/`tsc`) + OWASP Dependency-Check e SBOM CycloneDX. | **PASS** | [quickstart.md](quickstart.md) |
| **G8** | Campos obrigatórios `nonAdvisoryDisclaimer` e `lagDisclosureNotice` presentes no banco (`NOT NULL`) e nos schemas OpenAPI de `Detalhe`, `Aceleração`, `Relatórios` e `Fundos 13F`; zero linguagem prescritiva. | **PASS** | [contracts/openapi.yaml](contracts/openapi.yaml), [data-model.md](data-model.md), [research.md](research.md) |

**Conclusão dos Portões**: **8/8 PASS** (Pré-Design e Pós-Design) — sem desvios constitucionais.

## Project Structure

### Documentation (this feature)

```text
specs/004-stocks-inteligencia/
├── plan.md                      # Este plano (/speckit-plan)
├── research.md                  # Fase 0: fontes gratuitas, cotas, calendário NYSE, Aceleração 0–100 e fallback IA
├── data-model.md                # Fase 1: schema st_*, hipertabela 5Y e plano Flyway V040–V046 (+ slots livres V047–V049)
├── quickstart.md                # Fase 1: cenários de validação ponta a ponta, segurança e testes
├── contracts/
│   ├── openapi.yaml             # Fase 1: contrato OpenAPI 3.1 das 13 subvisões (/api/v1/stocks/**)
│   └── modulith-api.md          # Fase 1: APIs públicas Spring Modulith e eventos expostos/consumidos
└── tasks.md                     # Fase 2 (/speckit-tasks — não criado por /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/
    │   │   ├── shared/                                  # Kernel aberto consumido (AiAnalysisPort, FxRatePort, SafeHttpClientPort, TextSanitizerPort, OwnerContextPort, Clock)
    │   │   └── stocks/                                  # Feature 004 — ApplicationModule isolado
    │   │       ├── package-info.java                    # Declaração @ApplicationModule(displayName = "Stocks Intelligence", allowedDependencies = {"shared"})
    │   │       ├── api/                                 # ÚNICO pacote público exposto a 001, 005 e 006
    │   │       │   ├── package-info.java                # Declaração @NamedInterface("api") (resolve "stocks :: api" no Spring Modulith)
    │   │       │   ├── StocksQuotePort.java
    │   │       │   ├── UsStocksMarketDataPort.java
    │   │       │   ├── StockSpotQuoteDto.java
    │   │       │   ├── StockSearchResultDto.java
    │   │       │   ├── UsStocksUniverseSnapshotDto.java
    │   │       │   ├── UsStockBubbleItemDto.java
    │   │       │   ├── StockDailyOhlcvDto.java
    │   │       │   ├── UsMarketSessionStatusDto.java
    │   │       │   ├── UsStocksQuotesRefreshedEvent.java
    │   │       │   ├── UsStocksDailyOhlcvClosedEvent.java
    │   │       │   └── UsStocksDailyReportPublishedEvent.java
    │   │       ├── domain/                              # Java puro (100% livre de Spring/JPA/Jackson/HTTP/Ta4j)
    │   │       │   ├── model/                           # StockInstrument, StockQuoteSnapshot, ComparisonSet, AccelerationScore, EarningsEvent, InstitutionalFund13f, DailyMarketReport, SubviewFreshness
    │   │       │   └── service/                         # UsMarketCalendar, AccelerationScoringService, PostEarningsReactionCalculator, SectorPerformanceAggregator, FundamentalMetricEvaluator, LiquidityClassifier, NarrativeGuardrailValidator, DeterministicQualitativeGenerator, DeterministicAccelerationNarrator, DeterministicReportGenerator
    │   │       ├── application/
    │   │       │   ├── port/in/                         # GetOverviewUseCase, QueryMarketScreenerUseCase, GetTickerDetailUseCase, SearchTickersUseCase, CompareStocksUseCase, GetEarningsUseCase, GetNewsUseCase, GetInsidersUseCase, GetFundsUseCase, GetEtfsUseCase, GetDividendsUseCase, GetEconomicCalendarUseCase, GetAccelerationUseCase, GetDailyReportsUseCase, GetSubviewsStatusUseCase
    │   │       │   ├── port/out/                        # Repositórios de domínio, MarketDataProviderPorts, TechnicalIndicatorCalculatorPort, StocksNarrativeAiPort
    │   │       │   └── service/                         # Casos de uso @Transactional / @Transactional(readOnly = true) + implementações de StocksQuotePort e UsStocksMarketDataPort + serviços de sincronização em lote
    │   │       └── adapter/
    │   │           ├── in/
    │   │           │   ├── web/                         # OverviewController, MarketController, TickerDetailController, CompareController, EarningsController, NewsController, InsidersController, FundsController, EtfsController, DividendsController, EconomicCalendarController, AccelerationController, ReportsController, StocksStatusController + DTOs record @Valid + MarketSortField allowlist
    │   │           │   └── scheduler/                   # UsQuotesIntradayScheduler (15m), UsDailyFundamentalsScheduler, UsQuarterly13fScheduler, UsDailyReportsScheduler (07:50 BRT & post-close ET)
    │   │           └── out/
    │   │               ├── persistence/                 # Entidades JPA st_* (separadas do domínio), Spring Data repositories, TimescaleDB batch writer, mappers
    │   │               ├── indicators/                  # Ta4jDecimalIndicatorAdapter (Ta4j 0.29.0 DecimalNum RSI-14 / SMA 20/50)
    │   │               ├── marketdata/                  # YahooFinanceBatchAdapter, SecEdgarAdapter (XBRL/Form 4/13F/N-PORT/8-K anti-XXE), FinnhubStocksAdapter (/quote, /stock/metric, /calendar/earnings, /company-news, /calendar/ipo), NasdaqCalendarAdapter, FredMacroAdapter (Resilience4j 403/429 failover + SafeHttpClientPort)
    │   │               └── ai/                          # StocksNarrativeAiAdapter (delega a shared AiAnalysisPort + fallback determinístico + NarrativeGuardrailValidator)
    │   └── resources/
    │       └── db/migration/
    │           ├── V040__stocks_instruments_quotes_and_freshness.sql
    │           ├── V041__stocks_ohlcv_daily_hypertable.sql
    │           ├── V042__stocks_macro_sectors_and_holidays.sql
    │           ├── V043__stocks_qualitative_earnings_and_events.sql
    │           ├── V044__stocks_news_and_insiders.sql
    │           ├── V045__stocks_funds_13f_etfs_and_dividends.sql
    │           └── V046__stocks_acceleration_reports_and_indexes.sql  # Slots livres reservados: V047, V048, V049 (pós-V049: V049_1__...)
    └── test/java/com/cryptostocks/
        ├── ArchitectureModularityTest.java              # Compartilhado: Spring Modulith verify() + ArchUnit
        └── stocks/
            ├── domain/                                  # Unitários puros: BigDecimal, calendário NYSE, Aceleração 0–100, reação inversa, fallback determinístico
            ├── application/                             # Casos de uso com mocks de ports (isolamento de falhas, limite 3 ações, reuso zero-dup)
            └── adapter/
                ├── in/web/                              # MockMvc + headers OWASP + Bucket4j 429 + SQLi sort allowlist + RFC 9457
                ├── out/marketdata/                      # WireMock + Resilience4j (failover 403/429 Yahoo/Nasdaq) + SSRF/XXE security tests
                └── out/persistence/                     # Testcontainers PG18/TimescaleDB + Flyway V040–V046 + NULLS LAST

frontend/
└── src/
    └── features/
        └── stocks/                                      # Feature 004 — 13 subvisões em React 19.3 + TS 7 + Tailwind 4.3
            ├── api/                                     # Cliente tipado derivado de contracts/openapi.yaml + hooks TanStack Query
            ├── components/                              # StocksSubnav (13 subvisões), FreshnessBanner, NonAdvisoryBadge, MacroStrip, StockPriceChart5Y (Lightweight Charts 5.3), NormalizedCompareChart (Lightweight Charts 5.3), QuickTickerSelector, NullableMetricCell (—)
            ├── pages/
            │   ├── StocksOverviewPage.tsx               # Overview + expansão de destaques + drawer de setor
            │   ├── StocksMarketPage.tsx                 # Mercado (TanStack Table 8.21 + filtros AND + NULLS LAST)
            │   ├── StockDetailPage.tsx                  # Detalhe da Ação (seletor rápido, 3 blocos PT-BR, balanços, insiders, notícias, 5Y)
            │   ├── StocksComparePage.tsx                # Comparar (1–3 ações, bloqueio 4ª/duplicata, gráfico normalizado)
            │   ├── StocksEarningsPage.tsx               # Balanço (Hoje / 7d / 30d / Todos)
            │   ├── StocksNewsPage.tsx                   # Notícias EUA filtráveis
            │   ├── StocksInsidersPage.tsx               # Insiders consolidado
            │   ├── StocksFundsPage.tsx                  # Fundos 13F + detalhe de carteira com aviso permanente de defasagem
            │   ├── StocksEtfsPage.tsx                   # ETFs amplos/temáticos + constituintes
            │   ├── StocksDividendsPage.tsx              # Dividendos EUA
            │   ├── StocksEconomicCalendarPage.tsx       # Calendário Econômico EUA (3 pontos + fuso BRT)
            │   ├── StocksAccelerationPage.tsx           # Aceleração (0–100 + selos cor + explicação PT-BR)
            │   └── StocksReportsPage.tsx                # Relatórios Diários (Pré-Mercado/Fechamento + arquivo + aviso fim de semana/feriado)
            └── __tests__/                               # Vitest + Testing Library (13 subvisões, guardrails, estados vazios e degradação)
```

**Structure Decision**: Selecionada a estrutura web monorepo modular padronizada pela Constituição (`backend/` com módulo Spring Modulith hexagonal `com.cryptostocks.stocks` e bloco Flyway exclusivo `V040`–`V049`, estruturado em **7 migrações iniciais consolidadas `V040`–`V046`** + **3 slots livres reservados `V047`–`V049`** + `frontend/src/features/stocks/` com 13 páginas dedicadas e componentes compartilháveis), assegurando colisão zero com os demais 6 módulos (`001`–`003`, `005`–`007`), isolamento rigoroso de dependências verificado em build e extração futura sem reescrita do domínio.

### Política Oficial de Evolução Flyway Pós-Faixa (`V040`–`V049`)

- O módulo `stocks` ocupa inicialmente apenas `V040`–`V046` (7 migrações coesas), preservando **3 slots livres reservados (`V047`, `V048`, `V049`)** para evoluções incrementais da Fase 1/Fase 2.
- Quando todos os slots até `V049` forem consumidos no futuro, toda nova migração do módulo `stocks` **DEVE** obrigatoriamente utilizar sub-versionamento nativo do Flyway (`V049_1__<descricao>.sql`, `V049_2__<descricao>.sql`, ...) e **JAMAIS** cruzar para a faixa reservada de outro módulo (`V001`–`V039` ou `V050`–`V079`).

## Complexity Tracking

Nenhuma violação constitucional identificada nos portões `G1`–`G8` (Pré-Design e Pós-Design). Nenhuma exceção arquitetural requerida.
