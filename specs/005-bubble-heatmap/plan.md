# Implementation Plan: Bubble — Mapa Visual Interativo de Mercado em Bolhas

**Branch**: `005-bubble-heatmap` | **Date**: 2026-11-26 | **Spec**: [specs/005-bubble-heatmap/spec.md](spec.md)

**Input**: Feature specification from `/specs/005-bubble-heatmap/spec.md`

## Summary

O módulo **Bubble (`005-bubble-heatmap`)** entrega um mapa visual interativo em bolhas de alta performance com paridade integral de controles nos mercados **Cripto** (Top 250 reutilizado de `002 radar`), **Ações Americanas** (Top 200 reutilizado de `004 stocks`) e **Mercado B3** (Top 100 ações mais líquidas ingeridas pelo próprio módulo `bubble`), com quatro janelas temporais (`1h`, `24h/1d`, `1w`, `1m`), três métricas de dimensionamento (`Variação de Preço %`, `Capitalização de Mercado`, `Variação de Market Cap`), faixas de ranking em blocos de 100 com auto-clamping seguro e painel de inspeção individual contendo atalho em 1 clique para o gráfico rápido de Cripto (`002`) ou `Detalhe da Ação` EUA (`004`).

Tecnicamente, o backend é implementado como o módulo Spring Modulith `com.cryptostocks.bubble` em arquitetura hexagonal (Java 25 LTS + Spring Boot `4.1.3` + Spring Modulith `2.1.2` + PostgreSQL `18` + TimescaleDB `2.31.2`), operando em cadência de **30 minutos** sobre fontes **100% gratuitas**: zero chamadas externas duplicadas para Cripto e Ações EUA (via `CryptoMarketDataPort` e `UsStocksMarketDataPort`), e ingestão enxuta do Top 100 B3 via `brapi.dev /api/quote/list` (1 requisição por ciclo = **~2,3% da cota gratuita mensal**), cruzada diariamente com `GetPortfolioDay` (`IBXX`/`IBOV`) da B3 e persistida em hipertabela TimescaleDB (`bb_b3_quote_snapshot`, retenção 60d + backfill noturno Yahoo `.SA`) para cálculo determinístico em `BigDecimal` das quatro janelas. Um avaliador puro de domínio (`MarketSessionEvaluator`) aplica independentemente fusos, horário de verão e feriados assimétricos consumindo feriados e status de sessão NYSE/Nasdaq **estritamente** de `004-stocks-inteligencia` via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` (**ZERO duplicação de feriados EUA em `bb_*`**) e mantendo em `bb_market_calendar_holiday` (`CHECK (market = 'B3')`) exclusivamente o calendário da B3, garantindo janela `1h` neutra e zerada (`0,0%`) em pré-mercado e mercado fechado sem banners de erro. No frontend (React `19.3.1` + TypeScript `7.0.2` + Vite `8.4.0` + Tailwind CSS `4.3.5`), a visualização combina compressão monotônica de outliers calculada em `BigDecimal` no domínio com simulação física `d3-force@3.0.1` renderizada em `<canvas>` 2D High-DPI acessível por teclado/toque, cancelamento de requisições concorrentes via `AbortController` + TanStack Query 5 e layout responsivo Desktop/Mobile.

## Technical Context

**Language/Version**: Java 25 LTS (Temurin `25.x`, Virtual Threads habilitadas, ZGC geracional) no backend; TypeScript `7.0.2` (`strict: true`, zero `any`) no frontend.

**Primary Dependencies**: Backend: Spring Boot `4.1.3` (Spring Framework 7, Spring Security 7, Jackson 3 `tools.jackson.*`), Spring Modulith `2.1.2`, Flyway `13.13.0` (`spring-boot-starter-flyway` + `flyway-database-postgresql`), Spring Cache + Caffeine `3.3.1` (pronto para perfil `redis`), Resilience4j `2.4.0`, Bucket4j `8.22.0` (`bucket4j_jdk17-core`), OWASP Java HTML Sanitizer `20261110.1`. Frontend: React `19.3.1`, Vite `8.4.0`, Tailwind CSS `4.3.5` (`@tailwindcss/vite`), React Router `8.5.3`, `@tanstack/react-query@5.108.4`, `d3-force@3.0.1` (`@types/d3-force@3.0.10`), TradingView Lightweight Charts `5.3.0` (via `QuickChartModal` compartilhado).

**Storage**: PostgreSQL `18` + TimescaleDB `2.31.2` (`timescale/timescaledb:2.31.2-pg18`), migrações exclusivas Flyway no bloco primário `V050`–`V059` (atualmente `V050`–`V054` usados, **5 slots livres** em `V055`–`V059`; **Política Oficial de Sub-Versionamento Pós-Faixa**: uma vez esgotado `V050`–`V059`, futuras migrações DEVEM usar sub-versões Flyway `V059_1__...`, `V059_2__...` e nunca invadir a faixa de outro módulo), `ddl-auto=validate`, `open-in-view=false`; tabelas dedicadas `bb_b3_instrument`, `bb_b3_quote_snapshot` (hipertabela TimescaleDB 30m, chunks de 7 dias, compressão após 14 dias, retenção 60 dias), `bb_bubble_snapshot` (projeção materializada 30m), `bb_market_calendar_holiday` (**exclusivamente B3**, `CHECK (market = 'B3')` — feriados/sessão NYSE/Nasdaq consumidos estritamente de `004-stocks-inteligencia` via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`, zero duplicação de `st_us_market_holiday`) e `bb_refresh_run`, todas com `NUMERIC(20,8)`/`NUMERIC(28,8)`/`NUMERIC(10,4)` e `TIMESTAMPTZ` UTC.

**Testing**: JUnit 5 + AssertJ (domínio `BigDecimal`, compressão de outliers e máquina de estados NYSE/B3/Cripto com `Clock.fixed`), Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18` + Flyway real), Spring Modulith `ApplicationModules.verify()` + ArchUnit `1.5.1`, MockMvc + Spring Security Test (headers OWASP, validação `@Valid`, RFC 9457, Bucket4j `429`, bloqueio anti-SSRF), `tsc --noEmit` + Vitest `5.1.2` + Testing Library + Playwright (race conditions com `AbortController`, outlier `+467%`, responsividade Desktop/Mobile), OWASP Dependency-Check `13.0.0` + CycloneDX SBOM + `npm audit`.

**Target Platform**: Aplicação Web SPA responsiva (Desktop amplo e Mobile retrato/paisagem em navegadores modernos) servida sobre API REST stateless Linux/Docker JVM 25.

**Project Type**: Aplicação Web Monorepo (`backend/` Monólito Modular Spring Modulith + `frontend/` SPA React/TypeScript + `infra/` Docker Compose).

**Performance Goals**: Tempo de atualização visual completa < 2s em 95% das trocas de filtro (`SC-002`); latência p95 do backend `/api/v1/bubble/map` < 150ms (leitura sobre `bb_bubble_snapshot` + Caffeine L1 + `304 Not Modified`); renderização suave a 60 FPS no `<canvas>` High-DPI para até 100 bolhas simultâneas em Desktop e Mobile com estabilização física < 300ms.

**Constraints**: Fontes 100% gratuitas (`brapi.dev /api/quote/list` <= 2,5% da cota de 15.000 req/mês; 0 chamadas externas duplicadas para Cripto e EUA); cadência de 30 minutos; proibição absoluta de `double`/`float` em Java e `DOUBLE PRECISION`/`REAL` no PostgreSQL; estrita conformidade OWASP ASVS L2 sem login na Fase 1 (pronto para JWT/OAuth2 Fase 2); postura estritamente informacional e não-custodial; zero `dangerouslySetInnerHTML`.

**Scale/Scope**: 1 módulo de domínio Spring Modulith (`com.cryptostocks.bubble`), 3 mercados (`Top 250 Cripto`, `Top 200 Ações EUA`, `Top 100 B3` = 550 ativos no universo total, renderizados em fatias de até 100 bolhas), 3 endpoints REST sob `/api/v1/bubble/**`, 5 tabelas `bb_*` (`V050`–`V054`), 1 feature frontend (`frontend/src/features/bubble/`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Design (Antes da Fase 0) e Revalidação Pós-Design (Após a Fase 1)

| Portão | Princípio | Pré-Design | Pós-Design | Evidência Concreta nos Artefatos de `005-bubble-heatmap` |
|---|---|---|---|---|
| **G1 — Fronteiras Modulares e Pureza Hexagonal** | Princípio I | **PASS** | **PASS** | Módulo exclusivo `com.cryptostocks.bubble` (`@ApplicationModule(displayName = "Bubble Heatmap", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`) segregado em `api/`, `domain/`, `application/` (`port/in`, `port/out`, `service`) e `adapter/` (`in/web`, `in/scheduler`, `out/persistence`, `out/marketdata`). `domain` 100% Java puro (sem Spring/JPA/Jackson/HTTP). Zero `JOIN`/FK para tabelas de outros módulos e **zero duplicação de `st_us_market_holiday`** (`bb_market_calendar_holiday` restrita a `B3`; sessões/feriados EUA consumidos estritamente via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`), verificado por `ApplicationModules.verify()` e `ArchUnit 1.5.1`. |
| **G2 — Precisão Financeira, Temporal e Modelagem PostgreSQL/Flyway** | Princípio II *(NON-NEGOTIABLE)* | **PASS** | **PASS** | ZERO `double`/`float` em Java e ZERO `DOUBLE PRECISION`/`REAL` no SQL. Até a compressão de outliers em `BubbleScalePolicy` usa 100% `BigDecimal` com `BigDecimal.sqrt(MathContext(16, HALF_EVEN))` ([research.md](research.md)). Banco usa exclusivamente `NUMERIC(20,8)`, `NUMERIC(28,8)`, `NUMERIC(10,4)` e `TIMESTAMPTZ` UTC com avaliação via `Clock` injetável e `ZoneId` explícito (`UTC`, `America/New_York`, `America/Sao_Paulo`). Migrações versionadas `V050`–`V054` (5 slots livres `V055`–`V059` + política oficial de sub-versões `V059_1__...`, `V059_2__...` após esgotamento do bloco primário, `ddl-auto=validate`) + Caffeine via Spring Cache pronto para Redis ([data-model.md](data-model.md)). |
| **G3 — Fronteira de Titularidade (`owner_id`) e Prontidão para Login** | Princípio III *(NON-NEGOTIABLE)* | **PASS** | **PASS** | O módulo `bubble` não persiste entidades privadas de usuário: todas as 5 tabelas `bb_*` armazenam exclusivamente dados globais de mercado e calendário B3 (zero risco de IDOR/BOLA). O estado de filtros é efêmero de sessão/URL (`FR-002`). Ainda assim, controllers são 100% stateless, `OwnerContextPort` (`shared`) permanece integrado para prontidão transparente de JWT/OAuth2 Fase 2, e a política para futuras tabelas pessoais (`V055`–`V059` / `V059_1__...`) exige `owner_id UUID NOT NULL` + `FORCE ROW LEVEL SECURITY` ([data-model.md](data-model.md)). |
| **G4 — Hardening OWASP ASVS, Zero JPA na API e Segurança de I/O** | Princípio III *(NON-NEGOTIABLE)* | **PASS** | **PASS** | Spring Security 7 ativo com cabeçalhos obrigatórios (CSP, `nosniff`, `DENY`, `Referrer-Policy`, `Permissions-Policy`, HSTS), CORS por allowlist, Actuator restrito, Bucket4j `429` em `/api/v1/bubble/**`, DTOs `record` imutáveis com `@Valid` e regex estrita de ticker `^[A-Z0-9][A-Z0-9.\-]{0,15}$`, zero `@Entity` na API, sanitização OWASP em metadados externos B3, anti-SSRF via `SafeHttpClientPort` (HTTPS-only, allowlist `brapi.dev`/`sistemaswebb3-listados.b3.com.br`/`query1.finance.yahoo.com`/`fc.yahoo.com`, `Redirect.NEVER`, anti-DNS-rebinding), segredos apenas via env (`BRAPI_TOKEN` opcional) e erros canônicos RFC 9457 `ProblemDetail` ([openapi.yaml](contracts/openapi.yaml)). |
| **G5 — Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa** | Princípio IV | **PASS** | **PASS** | 0 chamadas externas para Cripto e Ações EUA (reuso integral via `002` e `004`). Ingestão B3 Top 100 via `brapi.dev /api/quote/list` consome **~2,3% da cota mensal gratuita** (352–374 de 15.000 req/mês), apoiada por B3 `GetPortfolioDay` (keyless) e Yahoo `.SA` backfill/fallback. Resilience4j (`CircuitBreaker`, `TimeLimiter`, `Retry` com backoff+jitter, `RateLimiter`) + *stale-while-revalidate* sobre `bb_bubble_snapshot` com falha isolada por mercado e botão de nova tentativa ([research.md](research.md)). |
| **G6 — Engenharia Java/Spring Boot, Frontend React/TS e OpenAPI 3.1** | Princípio V | **PASS** | **PASS** | Java 25 LTS (`record`, `sealed interface`, injeção por construtor sem `@Autowired` em campos, `@Transactional(readOnly = true)` em leituras, zero chamadas HTTP dentro de `@Transactional`, controllers enxutos). Frontend React `19.3.1` + TypeScript `7.0.2` `strict` + Vite `8.4.0` + Tailwind CSS `4.3.5` tipado via OpenAPI 3.1 (`openapi.yaml`), `AbortController` contra race conditions, zero `dangerouslySetInnerHTML`, moedas padronizadas (`USD` para Cripto/EUA, `BRL` para B3), acessibilidade por teclado/toque e responsividade Desktop/Mobile. |
| **G7 — Pirâmide de Testes e Verificação de Supply Chain** | Princípio V | **PASS** | **PASS** | Cobertura completa definida em [quickstart.md](quickstart.md): unitários de domínio (`BubbleScalePolicyTest`, `MarketSessionEvaluatorTest`, `BubbleDeltaCalculatorTest`), integração real com Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18` + Flyway `V050`–`V054`), contrato/segurança (`BubbleWebSecurityTest`, `B3OutboundSsrfTest`), arquitetura (`ApplicationModules.verify()` + `ArchUnit 1.5.1`), frontend (`tsc --noEmit`, Vitest, race conditions `AbortController`, mobile) e SCA (`OWASP Dependency-Check` + `CycloneDX SBOM` + `npm audit`). |
| **G8 — Postura Estritamente Informativa e Não-Custodial** | Princípio VI *(NON-NEGOTIABLE)* | **PASS** | **PASS** | Campo obrigatório `nonAdvisoryNotice` retornado pela API e renderizado de forma visível no mapa e no painel de inspeção (`NonAdvisoryNotice`); proibição absoluta de recomendações de compra/venda; escopo 100% não-custodial sem credenciais ou integração de ordens em corretoras. |

**Resultado dos Portões**: **8/8 PASS** (Pré-Design e Pós-Design), com **0 violações** e **0 exceções**.

## Project Structure

### Documentation (this feature)

```text
specs/005-bubble-heatmap/
├── plan.md                      # Este arquivo (/speckit-plan)
├── research.md                  # Decisões Phase 0 (cotas B3 2,3%, sessões EUA/B3, outlier BigDecimal + Canvas, AbortController)
├── data-model.md                # Modelo relacional + hipertabela TimescaleDB bb_* (V050–V059) e máquina de estados
├── quickstart.md                # Cenários executáveis de validação ponta a ponta, segurança e testes
├── contracts/
│   ├── openapi.yaml             # Contrato REST OpenAPI 3.1 (/api/v1/bubble/map, /assets/{market}/{symbol}, /sessions)
│   └── modulith-api.md          # Contratos Spring Modulith consumidos (002, 004, shared) e expostos (bubble)
└── tasks.md                     # Saída futura do /speckit-tasks (NÃO criado nesta etapa)
```

### Source Code (repository root)

```text
backend/
├── pom.xml                                                             # Monólito Modular (Java 25, Spring Boot 4.1.3, Modulith 2.1.2)
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/bubble/
    │   │   ├── package-info.java                                       # @ApplicationModule(displayName = "Bubble Heatmap", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})
    │   │   ├── api/
    │   │   │   ├── package-info.java                                   # @NamedInterface("api")
    │   │   │   └── MarketSessionStatusPort.java                        # Contrato público de leitura de sessões NYSE/B3/Cripto
    │   │   ├── domain/                                                 # Java 25 puro — ZERO Spring, JPA, Jackson, HTTP, double/float
    │   │   │   ├── BubbleMarket.java
    │   │   │   ├── BubbleTimeframe.java
    │   │   │   ├── BubbleMetric.java
    │   │   │   ├── RankRange.java
    │   │   │   ├── MarketSessionStatus.java                            # CONTINUOUS_24_7 | OPEN | PRE_MARKET | CLOSED
    │   │   │   ├── MarketSessionState.java                             # record imutável com referenceCloseAt e holidayName
    │   │   │   ├── MarketCalendarRule.java                             # Regra de calendário B3 (bb_market_calendar_holiday)
    │   │   │   ├── MarketSessionEvaluator.java                         # Máquina de estados independente (UTC / B3 local / US via 004 + guarda 1h)
    │   │   │   ├── BubbleDirection.java                                # POSITIVE | NEGATIVE | NEUTRAL
    │   │   │   ├── BubbleAsset.java
    │   │   │   ├── BubbleProjection.java
    │   │   │   ├── BubbleScalePolicy.java                              # Compressão hiperbólica de outliers 100% BigDecimal.sqrt
    │   │   │   ├── BubbleDeltaCalculator.java                          # Cálculo determinístico 1h/24h/1w/1m B3 em BigDecimal
    │   │   │   └── BubbleException.java                                # sealed hierarchy (MarketUnavailable, AssetNotFound)
    │   │   ├── application/
    │   │   │   ├── port/in/
    │   │   │   │   ├── GetBubbleMapUseCase.java
    │   │   │   │   ├── GetBubbleAssetDetailUseCase.java
    │   │   │   │   ├── GetMarketSessionsUseCase.java
    │   │   │   │   └── RefreshBubbleMarketUseCase.java
    │   │   │   ├── port/out/
    │   │   │   │   ├── CryptoBubbleSourcePort.java
    │   │   │   │   ├── UsStocksBubbleSourcePort.java
    │   │   │   │   ├── B3QuoteProviderPort.java
    │   │   │   │   ├── B3UniverseProviderPort.java
    │   │   │   │   ├── B3HistoryBackfillPort.java
    │   │   │   │   ├── BubbleSnapshotRepositoryPort.java
    │   │   │   │   ├── B3InstrumentRepositoryPort.java
    │   │   │   │   ├── B3QuoteSnapshotRepositoryPort.java
    │   │   │   │   ├── MarketCalendarHolidayRepositoryPort.java        # Exclusivamente calendário B3 (CHECK market = 'B3')
    │   │   │   │   └── RefreshRunRepositoryPort.java
    │   │   │   └── service/
    │   │   │       ├── BubbleMapQueryService.java                      # @Transactional(readOnly = true) + auto-clamping + 1h zeroing
    │   │   │       ├── BubbleAssetDetailService.java                   # @Transactional(readOnly = true) + deepLink resolver
    │   │   │       ├── MarketSessionQueryService.java                  # Implementa GetMarketSessionsUseCase e MarketSessionStatusPort
    │   │   │       ├── B3IngestionService.java                         # Orquestração HTTP fora de @Transactional + persistência atômica
    │   │   │       └── BubbleSnapshotMaterializerService.java          # Materialização 30m dos 3 mercados + stale-while-revalidate
    │   │   └── adapter/
    │   │       ├── in/web/
    │   │       │   ├── BubbleMapController.java                        # GET /api/v1/bubble/map (ETag, Cache-Control, @Valid)
    │   │       │   ├── BubbleAssetDetailController.java                # GET /api/v1/bubble/assets/{market}/{symbol}
    │   │       │   ├── MarketSessionController.java                    # GET /api/v1/bubble/sessions
    │   │       │   ├── dto/                                            # Java records imutáveis sincronizados com openapi.yaml
    │   │       │   └── BubbleWebMapper.java
    │   │       ├── in/scheduler/
    │   │       │   └── BubbleRefreshScheduler.java                     # Cadência 30m + disparos pós-abertura (09:35 ET / 10:05 BRT) + backfill 1×/noite
    │   │       ├── out/persistence/
    │   │       │   ├── entity/                                         # Entidades JPA bb_* isoladas do domínio
    │   │       │   ├── repository/                                     # Spring Data JPA + consultas nativas parametrizadas TimescaleDB
    │   │       │   ├── BubblePersistenceAdapter.java                   # Spring Cache (Caffeine L1, Redis-ready)
    │   │       │   └── BubblePersistenceMapper.java
    │   │       └── out/marketdata/
    │   │           ├── CryptoRadarModuleAdapter.java                   # Consome com.cryptostocks.radar.api.CryptoMarketDataPort
    │   │           ├── UsStocksModuleAdapter.java                      # Consome UsStocksMarketDataPort (getTop200BubbleSnapshot + getUsMarketSessionStatus)
    │   │           ├── BrapiListClientAdapter.java                     # brapi.dev /api/quote/list + Resilience4j + SafeHttpClientPort
    │   │           ├── B3GetPortfolioDayAdapter.java                   # B3 IBXX/IBOV diário + SafeHttpClientPort + TextSanitizerPort
    │   │           └── YahooSaBatchAdapter.java                        # Backfill 1mo noturno + fallback .SA + Resilience4j
    │   └── resources/db/migration/
    │       ├── V050__bubble_create_b3_instrument.sql
    │       ├── V051__bubble_create_b3_quote_snapshot_hypertable.sql
    │       ├── V052__bubble_create_bubble_snapshot.sql
    │       ├── V053__bubble_create_market_calendar_holiday.sql         # Exclusivamente feriados/regras B3 (CHECK market = 'B3')
    │       └── V054__bubble_create_refresh_run.sql
    └── test/java/com/cryptostocks/bubble/
        ├── domain/
        │   ├── BubbleScalePolicyTest.java                              # Outlier +467%/+1000%/-90%, 0,0% uniforme, 100% BigDecimal
        │   ├── MarketSessionEvaluatorTest.java                         # DST NY/SP, pré-mercado, feriados assimétricos EUA vs Brasil
        │   └── BubbleDeltaCalculatorTest.java                          # Cálculo exato 1h/24h/1w/1m B3 + market cap ausente
        ├── adapter/in/web/
        │   └── BubbleWebSecurityTest.java                              # MockMvc, headers OWASP, @Valid, RFC 9457, ETag 304, Bucket4j 429
        ├── adapter/out/marketdata/
        │   └── B3OutboundSsrfTest.java                                 # Allowlist SSRF, bloqueio redirects/IPs privados, Resilience4j fallback
        ├── integration/
        │   ├── BubblePersistenceIntegrationTest.java                   # Testcontainers PG18 + TimescaleDB + Flyway V050–V054
        │   └── BubbleMapPreMarketIntegrationTest.java                  # Fluxo fim-a-fim pré-mercado 1h zerado e auto-clamping
        └── BubbleArchitectureTest.java                                 # Spring Modulith verify() + ArchUnit pureza de domínio

frontend/
└── src/features/bubble/
    ├── api/
    │   ├── bubbleApiClient.ts                                          # Cliente tipado derivado de openapi.yaml + suporte a AbortSignal/ETag
    │   ├── bubbleTypes.ts                                              # Tipos estritos (zero any) gerados/espelhados do OpenAPI 3.1
    │   └── useBubbleQueries.ts                                         # TanStack Query 5 (map, detail, sessions) com cancelamento automático
    ├── model/
    │   ├── bubbleState.ts                                              # Estado dos filtros, persistência em URL, regra de auto-clamping
    │   ├── bubbleCanvasLayout.ts                                       # Mapeamento visualWeight -> raio responsivo [rMin, rMax] + packing <= 62%
    │   └── bubbleFormatters.ts                                         # Formatação exata de decimal string (USD/BRL, Mi/Bi/Tri, +/-/0,0%)
    ├── components/
    │   ├── BubbleToolbar.tsx                                           # Seletores paritários: Mercado, Janela, Métrica, Faixa + contagem real
    │   ├── BubbleSessionBanner.tsx                                     # Selo contextual de sessão (pré-mercado/fechado/feriado/referenceCloseAt)
    │   ├── BubbleCanvas.tsx                                            # d3-force 3.0.1 + <canvas> High-DPI + ResizeObserver + hit-testing
    │   ├── BubbleAccessibleOverlay.tsx                                 # Camada semântica focável por teclado/leitor de tela sincronizada ao canvas
    │   ├── BubbleDetailDrawer.tsx                                      # Drawer desktop / bottom sheet mobile + atalho 1 clique (002/004) + aviso
    │   └── BubbleErrorState.tsx                                        # Estado amigável isolado por mercado com botão "Tentar novamente"
    ├── pages/
    │   └── BubblePage.tsx                                              # Página principal do módulo (/bubble) preservando estado e responsividade
    └── __tests__/
        ├── BubblePage.raceCondition.test.tsx                           # 5+ trocas rápidas < 3s + AbortController (SC-006)
        ├── BubbleCanvas.outlierAndMobile.test.tsx                      # Outlier +467%, 1h pré-mercado 0,0%, viewports desktop/mobile (SC-004/005/007)
        └── BubbleDetailDrawer.deepLink.test.tsx                        # Atalhos 1 clique Cripto (modal) / EUA (/stocks/ticker/:symbol) / B3 (in-panel)
```

**Structure Decision**: Adotou-se a estrutura canônica de monorepo web (`backend/` + `frontend/` + `infra/`) definida na Constituição e em `shared-tech-research.md`, confinando todo o código do recurso `005-bubble-heatmap` ao módulo Spring Modulith `backend/src/main/java/com/cryptostocks/bubble/`, às migrações Flyway `V050`–`V054` (bloco primário `V050`–`V059`, 5 slots livres `V055`–`V059`; esgotado o bloco primário, evoluir exclusivamente via sub-versões Flyway `V059_1__...`, `V059_2__...` sem jamais cruzar para a faixa de outro módulo) em `backend/src/main/resources/db/migration/` e à feature `frontend/src/features/bubble/`. Essa organização assegura colisão zero com os outros 6 módulos da plataforma, verificação automática de fronteiras via `ApplicationModules.verify()` e `ArchUnit 1.5.1`, e futura extração independente do módulo `bubble` sem reescrita do domínio.

## Complexity Tracking

Nenhuma violação ou exceção aos Princípios I–VI nem aos Portões Constitucionais `G1`–`G8` foi necessária no desenho do módulo `005-bubble-heatmap`.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|---|---|---|
| Nenhuma | N/A | N/A |
