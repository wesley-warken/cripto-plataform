# Tasks: Bubble — Mapa Visual Interativo de Mercado em Bolhas

**Input**: Documentos de design em `/specs/005-bubble-heatmap/`  
**Prerequisites**: `plan.md` (obrigatório), `spec.md` (obrigatório), `data-model.md`, `contracts/openapi.yaml`, `contracts/modulith-api.md`, `research.md`, `quickstart.md`, `DESIGN.md`, `.specify/memory/constitution.md`

**Pré-requisitos Upstream (Módulos Irmãos)**:
- `007` / `shared` (`com.cryptostocks.shared`, `OPEN`): `OwnerContextPort`, `SafeHttpClientPort`, `TextSanitizerPort`, `Clock` UTC e `GlobalProblemDetailHandler` (RFC 9457).
- `002` / `radar` (`radar :: api`): `com.cryptostocks.radar.api.CryptoMarketDataPort.getTop250Quotes()` (reuso de Top 250 Cripto sem chamadas externas duplicadas) e `QuickChartModal` (`/api/v1/radar/assets/{symbol}/inline-chart`).
- `004` / `stocks` (`stocks :: api`): `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getTop200BubbleSnapshot()` (reuso de Top 200 Ações EUA sem chamadas externas duplicadas), `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` (fonte única autoritativa de feriados/sessões NYSE/Nasdaq sobre `st_us_market_holiday` — **zero duplicação em `bb_*`**), `UsStocksQuotesRefreshedEvent` e rota `/stocks/ticker/:symbol`.

**Tests**: Incluídos em conformidade com o Portão Constitucional **G7** (Pirâmide de Testes: JUnit 5/AssertJ de domínio `BigDecimal`, Testcontainers PostgreSQL 18 + TimescaleDB + Flyway `V050`–`V054`, MockMvc/Spring Security/Bucket4j/anti-SSRF, Spring Modulith `ApplicationModules.verify()` + ArchUnit `1.5.1`, `tsc --noEmit` + Vitest + Testing Library).

**Organization**: Tarefas agrupadas por User Story na ordem exata de prioridade de `spec.md` (`US1` P1 → `US2` P2 → `US3` P3) para viabilizar implementação e validação independentes.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode executar em paralelo (arquivos distintos, sem dependência de tarefa incompleta na mesma onda)
- **[Story]**: User Story atendida (`[US1]`, `[US2]`, `[US3]`), usada exclusivamente nas fases de User Story
- Todas as tarefas incluem caminhos exatos de arquivos (`backend/src/...`, `frontend/src/...`, `infra/...`) e citações explícitas a `data-model.md` para campos restritos

---

## Phase 1: Setup (Infraestrutura do Módulo e Pré-requisitos Compartilhados)

**Purpose**: Inicializar fronteiras do módulo Spring Modulith `com.cryptostocks.bubble`, configurar resiliência/cache/rate-limit, preparar dependências frontend (`d3-force`, `transitions.dev`, `reactbits.dev`) e tipagem OpenAPI 3.1.

- [ ] T001 Criar estrutura hexagonal de pacotes e declarar `@ApplicationModule(displayName = "Bubble Heatmap", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})` em `backend/src/main/java/com/cryptostocks/bubble/package-info.java` e `@NamedInterface("api")` em `backend/src/main/java/com/cryptostocks/bubble/api/package-info.java`, validando os contratos upstream de `007` (`shared`), `002` (`radar :: api`) e `004` (`stocks :: api`) conforme `specs/005-bubble-heatmap/contracts/modulith-api.md`
- [ ] T002 [P] Configurar perfis Resilience4j (`brapiList`, `b3PortfolioDay`, `yahooSa` com `CircuitBreaker`, `TimeLimiter` 10s, `Retry` com backoff+jitter e `RateLimiter`), caches Spring Cache + Caffeine (`bubbleMapCache`, `bubbleDetailCache`, `bubbleSessionsCache`, TTL 60s, Redis-ready), Bucket4j (`/api/v1/bubble/**`, 120 req/min) e variável opcional `BRAPI_TOKEN` em `backend/src/main/resources/application.yml` e `infra/.env.example`
- [ ] T003 [P] Adicionar `d3-force@3.0.1` e `@types/d3-force@3.0.10` (verificando `@tanstack/react-table@8.21.3`, `lucide-react@1.82.0` e `motion@14.14.0`, zero GSAP/Hugeicons) em `frontend/package.json` e instalar/validar receitas CSS `transitions.dev` (`tabs-sliding`, `menu-dropdown`, `panel-reveal`, `skeleton-reveal`, `tooltip`, `icon-swap`, `banner-stacking`) em `frontend/src/shared/motion/` e `StatusMark-TS-TW` em `frontend/src/shared/components/reactbits/StatusMark.tsx` conforme `DESIGN.md`
- [ ] T004 [P] Criar tipos TypeScript `strict` (zero `any`, `DecimalString`, enums e `ProblemDetail` RFC 9457 sincronizados com `specs/005-bubble-heatmap/contracts/openapi.yaml`) em `frontend/src/features/bubble/api/bubbleTypes.ts` e cliente HTTP tipado com suporte a `AbortSignal` e `ETag`/`If-None-Match` em `frontend/src/features/bubble/api/bubbleApiClient.ts`

---

## Phase 2: Foundational (Migrações `V050`–`V054`, Domínio Base, Persistência e Ingestão 30m)

**Purpose**: Infraestrutura bloqueante que DEVE estar concluída antes de qualquer User Story — esquema `bb_*` no PostgreSQL 18 + TimescaleDB (`V050`–`V054`), modelos e portas hexagonais, persistência com Caffeine, adaptadores inter-módulos sem chamadas externas duplicadas (`002`/`004`) e ingestão gratuita Top 100 B3 (`brapi.dev` 1 chamada/ciclo + `GetPortfolioDay` + Yahoo `.SA` + materialização 30m).

**⚠️ CRITICAL**: Nenhuma tarefa de User Story (Phase 3+) pode iniciar antes da conclusão desta fase.

- [ ] T005 Criar migração Flyway `backend/src/main/resources/db/migration/V050__bubble_create_b3_instrument.sql` definindo a tabela `bb_b3_instrument` e o índice parcial `idx_bb_b3_instrument_active_rank` segundo `data-model.md` (`bb_b3_instrument.symbol`, `bb_b3_instrument.yahoo_symbol`, `bb_b3_instrument.name`, `bb_b3_instrument.sector`, `bb_b3_instrument.logo_url`, `bb_b3_instrument.ibrx100_member`, `bb_b3_instrument.ibov_member`, `bb_b3_instrument.liquidity_rank`, `bb_b3_instrument.active`, `bb_b3_instrument.last_universe_sync_at`, `bb_b3_instrument.created_at`, `bb_b3_instrument.updated_at`)
- [ ] T006 Criar migração Flyway `backend/src/main/resources/db/migration/V051__bubble_create_b3_quote_snapshot_hypertable.sql` (depende de T005) criando a hipertabela TimescaleDB `bb_b3_quote_snapshot` (`chunk_time_interval => INTERVAL '7 days'`, compressão colunar após 14 dias, política de retenção de 60 dias e índice `idx_bb_b3_quote_kind_time`) segundo `data-model.md` (`bb_b3_quote_snapshot.symbol`, `bb_b3_quote_snapshot.captured_at`, `bb_b3_quote_snapshot.snapshot_kind`, `bb_b3_quote_snapshot.price_brl`, `bb_b3_quote_snapshot.market_cap_brl`, `bb_b3_quote_snapshot.volume_brl`, `bb_b3_quote_snapshot.reported_change_24h_pct`, `bb_b3_quote_snapshot.source_provider`)
- [ ] T007 [P] Criar migração Flyway `backend/src/main/resources/db/migration/V052__bubble_create_bubble_snapshot.sql` criando a projeção materializada `bb_bubble_snapshot`, as chaves únicas `uq_bb_bubble_snapshot_market_symbol` e `uq_bb_bubble_snapshot_market_rank` e o índice `idx_bb_bubble_snapshot_market_rank_range` segundo `data-model.md` (`bb_bubble_snapshot.id`, `bb_bubble_snapshot.market`, `bb_bubble_snapshot.symbol`, `bb_bubble_snapshot.name`, `bb_bubble_snapshot.rank_position`, `bb_bubble_snapshot.currency`, `bb_bubble_snapshot.unit_price`, `bb_bubble_snapshot.market_cap`, `bb_bubble_snapshot.pct_1h`, `bb_bubble_snapshot.pct_24h`, `bb_bubble_snapshot.pct_1w`, `bb_bubble_snapshot.pct_1m`, `bb_bubble_snapshot.mcap_delta_1h`, `bb_bubble_snapshot.mcap_delta_24h`, `bb_bubble_snapshot.mcap_delta_1w`, `bb_bubble_snapshot.mcap_delta_1m`, `bb_bubble_snapshot.reference_close_at`, `bb_bubble_snapshot.captured_at`, `bb_bubble_snapshot.source_module`, `bb_bubble_snapshot.source_stale`, `bb_bubble_snapshot.updated_at`)
- [ ] T008 [P] Criar migração Flyway `backend/src/main/resources/db/migration/V053__bubble_create_market_calendar_holiday.sql` criando a tabela `bb_market_calendar_holiday` restrita exclusivamente à B3 (`chk_bb_calendar_market_b3_only` com `CHECK (market = 'B3')`, `uq_bb_calendar_market_date`, zero linhas NYSE/Nasdaq) e semeando feriados oficiais B3 2026–2028, abertura tardia da Quarta-Feira de Cinzas (`13:00 BRT`) e janela estendida de inverno (`17:55 BRT`) segundo `data-model.md` (`bb_market_calendar_holiday.id`, `bb_market_calendar_holiday.market`, `bb_market_calendar_holiday.calendar_date`, `bb_market_calendar_holiday.entry_type`, `bb_market_calendar_holiday.session_open_local`, `bb_market_calendar_holiday.session_close_local`, `bb_market_calendar_holiday.holiday_name_pt`)
- [ ] T009 [P] Criar migração Flyway `backend/src/main/resources/db/migration/V054__bubble_create_refresh_run.sql` criando a tabela de auditoria operacional `bb_refresh_run` e o índice `idx_bb_refresh_run_market_finished` segundo `data-model.md` (`bb_refresh_run.id`, `bb_refresh_run.market`, `bb_refresh_run.started_at`, `bb_refresh_run.finished_at`, `bb_refresh_run.status`, `bb_refresh_run.assets_count`, `bb_refresh_run.source_provider`, `bb_refresh_run.failure_code`)
- [ ] T010 [P] Implementar enums, objetos de valor e exceções seladas em Java 25 puro (zero Spring/JPA/Jackson/HTTP, zero `double`/`float`): `BubbleMarket.java`, `BubbleTimeframe.java`, `BubbleMetric.java`, `RankRange.java`, `BubbleDirection.java` e `BubbleException.java` (`MarketUnavailable`, `AssetNotFound`) em `backend/src/main/java/com/cryptostocks/bubble/domain/`
- [ ] T011 [P] Implementar modelos imutáveis de domínio `BubbleAsset.java`, `BubbleProjection.java`, `MarketSessionStatus.java`, `MarketSessionState.java` e `MarketCalendarRule.java` em `backend/src/main/java/com/cryptostocks/bubble/domain/` validando invariantes de `data-model.md` (`bb_bubble_snapshot.market`, `bb_bubble_snapshot.currency`, `bb_bubble_snapshot.rank_position`, `bb_market_calendar_holiday.entry_type`, `bb_market_calendar_holiday.session_open_local`, `bb_market_calendar_holiday.session_close_local`)
- [ ] T012 [P] Definir portas hexagonais de saída para fontes de dados (`CryptoBubbleSourcePort.java`, `UsStocksBubbleSourcePort.java`, `B3QuoteProviderPort.java`, `B3UniverseProviderPort.java`, `B3HistoryBackfillPort.java`) em `backend/src/main/java/com/cryptostocks/bubble/application/port/out/`
- [ ] T013 [P] Definir portas hexagonais de saída de persistência (`BubbleSnapshotRepositoryPort.java`, `B3InstrumentRepositoryPort.java`, `B3QuoteSnapshotRepositoryPort.java`, `MarketCalendarHolidayRepositoryPort.java`, `RefreshRunRepositoryPort.java`) em `backend/src/main/java/com/cryptostocks/bubble/application/port/out/`
- [ ] T014 [P] Criar entidades JPA isoladas do domínio (`B3InstrumentEntity.java`, `B3QuoteSnapshotEntity.java`, `B3QuoteSnapshotId.java`, `BubbleSnapshotEntity.java`, `MarketCalendarHolidayEntity.java`, `RefreshRunEntity.java`) em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/persistence/entity/` alinhadas a `ddl-auto=validate` e às restrições canônicas de `data-model.md` (`bb_b3_instrument.symbol`, `bb_b3_instrument.yahoo_symbol`, `bb_b3_instrument.logo_url`, `bb_b3_instrument.liquidity_rank`, `bb_b3_quote_snapshot.price_brl`, `bb_b3_quote_snapshot.market_cap_brl`, `bb_b3_quote_snapshot.volume_brl`, `bb_b3_quote_snapshot.snapshot_kind`, `bb_b3_quote_snapshot.source_provider`, `bb_bubble_snapshot.rank_position`, `bb_bubble_snapshot.currency`, `bb_bubble_snapshot.unit_price`, `bb_bubble_snapshot.market_cap`, `bb_bubble_snapshot.source_module`, `bb_market_calendar_holiday.market`, `bb_market_calendar_holiday.entry_type`, `bb_refresh_run.status`, `bb_refresh_run.assets_count`)
- [ ] T015 Criar repositórios Spring Data JPA e consultas nativas parametrizadas TimescaleDB (`B3InstrumentJpaRepository.java`, `B3QuoteSnapshotJpaRepository.java`, `BubbleSnapshotJpaRepository.java`, `MarketCalendarHolidayJpaRepository.java`, `RefreshRunJpaRepository.java`) em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/persistence/repository/` (depende de T014)
- [ ] T016 Implementar `BubblePersistenceMapper.java` e `BubblePersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/persistence/` (depende de T013, T015), garantindo substituição atômica em lote por mercado em `bb_bubble_snapshot`, consultas por faixa `rank_position` e caching L1 Spring Cache Caffeine (`bubbleMapCache`, `bubbleDetailCache`, `bubbleSessionsCache`)
- [ ] T017 [P] Implementar `CryptoRadarModuleAdapter.java` (consumindo `com.cryptostocks.radar.api.CryptoMarketDataPort.getTop250Quotes()` para Top 250 Cripto sem chamadas externas) e `UsStocksModuleAdapter.java` (consumindo `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getTop200BubbleSnapshot()` para Top 200 EUA e `getUsMarketSessionStatus(Instant)` para calendário/sessão NYSE/Nasdaq com normalização `AFTER_HOURS` → `CLOSED`, zero chamadas externas) em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/marketdata/`
- [ ] T018 [P] Implementar `BrapiListClientAdapter.java` (ingestão Top 100 B3 em 1 única chamada `GET https://brapi.dev/api/quote/list?type=stock&sortBy=volume&sortOrder=desc&limit=100` via `SafeHttpClientPort`, sanitização OWASP via `TextSanitizerPort`, Resilience4j `brapiList` e `BRAPI_TOKEN` opcional) em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/marketdata/BrapiListClientAdapter.java`
- [ ] T019 [P] Implementar `B3GetPortfolioDayAdapter.java` (composição oficial diária `IBXX`/`IBOV` da B3 via `SafeHttpClientPort` + `TextSanitizerPort` + Resilience4j) e `YahooSaBatchAdapter.java` (backfill noturno `1mo` e fallback em 2 lotes de 50 tickers `.SA` via `SafeHttpClientPort` + Resilience4j) em `backend/src/main/java/com/cryptostocks/bubble/adapter/out/marketdata/`
- [ ] T020 [P] Implementar `BubbleDeltaCalculator.java` em `backend/src/main/java/com/cryptostocks/bubble/domain/BubbleDeltaCalculator.java` com aritmética 100% `BigDecimal` (`MathContext(20, RoundingMode.HALF_EVEN)`) para cálculo das janelas `1h`/`24h`/`1w`/`1m` da B3 a partir de `bb_b3_quote_snapshot` e derivação proporcional de `mcap_delta_*` (preservando `null` quando `data-model.md` `bb_b3_quote_snapshot.market_cap_brl` estiver ausente)
- [ ] T021 Implementar `RefreshBubbleMarketUseCase.java` em `backend/src/main/java/com/cryptostocks/bubble/application/port/in/RefreshBubbleMarketUseCase.java`, `B3IngestionService.java` (chamadas HTTP estritamente fora de `@Transactional`, persistência atômica em `bb_b3_instrument` e `bb_b3_quote_snapshot`) em `backend/src/main/java/com/cryptostocks/bubble/application/service/B3IngestionService.java` e `BubbleSnapshotMaterializerService.java` (materialização 30m de `CRYPTO`, `US_STOCKS` e `B3` em `bb_bubble_snapshot`, *stale-while-revalidate* preservando a última leitura válida e auditoria em `bb_refresh_run` citando `data-model.md` `bb_refresh_run.status`, `bb_refresh_run.assets_count`, `bb_refresh_run.source_provider`, `bb_refresh_run.failure_code`) em `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleSnapshotMaterializerService.java`
- [ ] T022 Implementar `BubbleRefreshScheduler.java` (cadência de 30 minutos, sincronização `IBXX`/`IBOV` às `09:00 BRT`, disparos pós-abertura `09:35 ET` e `10:05 BRT`, backfill noturno `1mo` Yahoo `.SA`) em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/scheduler/BubbleRefreshScheduler.java` e `UsStocksRefreshEventListener.java` (`@ApplicationModuleListener` em `UsStocksQuotesRefreshedEvent` para invalidação do cache L1) em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/event/UsStocksRefreshEventListener.java`
- [ ] T023 [P] Implementar núcleo puro de avaliação de sessão `MarketSessionEvaluator.java` (injeção de `Clock` UTC, `ZoneId` explícito `UTC`/`America/New_York`/`America/Sao_Paulo`, resolução base de `CRYPTO` 24/7, `B3` sobre `MarketCalendarRule` e `US_STOCKS` sobre estado recebido de `UsStocksBubbleSourcePort`) em `backend/src/main/java/com/cryptostocks/bubble/domain/MarketSessionEvaluator.java`

**Checkpoint**: Fundação pronta — banco `V050`–`V054`, persistência, ingestão gratuita Top 100 B3 e materialização de 30 min dos 3 mercados operacionais; implementação das User Stories pode começar.

---

## Phase 3: User Story 1 — Mapa Visual em Bolhas Multi-Mercado e Inspeção Rápida de Ativos (Priority: P1) 🎯 MVP

**Goal**: Entregar o mapa visual interativo em bolhas com visão padrão (`CRYPTO`, `24H`, `PRICE_CHANGE`, `1-100`), alternância entre `Cripto`, `Ações Americanas` e `Mercado B3` com moeda nativa (`USD`/`BRL`), compressão monotônica de outliers extremos (`+467%`) em `BigDecimal`, painel de inspeção de bolha com atalho em 1 clique (`QuickChartModal` de `002` para Cripto, `/stocks/ticker/:symbol` de `004` para EUA e inspeção completa no painel para B3), posicionamento não-consultivo (`NonAdvisoryNotice`) e estado de erro amigável isolado por mercado.

**Independent Test**: Abrir `/bubble`, confirmar estado padrão `Cripto` / `24h` / `Variação de Preço (%)` / `Top 1–100`, alternar para `Ações Americanas` (`USD`) e `Mercado B3` (`BRL`), validar que outliers `+467%` destacam-se sem esmagar demais bolhas, clicar/tocar/focar bolhas para inspecionar detalhes e acionar atalhos em 1 clique (preservando filtros ao fechar) e simular `503` em um mercado validando nova tentativa e troca livre para os outros dois.

### Testes da User Story 1 ⚠️

> **NOTE**: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação.

- [ ] T024 [P] [US1] Criar testes unitários de compressão hiperbólica de outliers (`+467%`, `+1000%`, `-90%`, variação `0,0%`, `mcap_delta = null`, estritamente monotônico e 100% `BigDecimal` sem `double`/`float`, `SC-005`) em `backend/src/test/java/com/cryptostocks/bubble/domain/BubbleScalePolicyTest.java`
- [ ] T025 [P] [US1] Criar testes frontend de inspeção de bolha, formatação `USD`/`BRL`, `NonAdvisoryNotice` obrigatório e atalhos em 1 clique (`RADAR_INLINE_CHART` abrindo `QuickChartModal` sem perder filtros, `STOCKS_DETAIL` navegando para `/stocks/ticker/:symbol`, `B3` autossuficiente no painel) em `frontend/src/features/bubble/__tests__/BubbleDetailDrawer.deepLink.test.tsx`

### Implementação da User Story 1

- [ ] T026 [P] [US1] Implementar política de escala e compressão hiperbólica de outliers 100% `BigDecimal.sqrt(MathContext(16, HALF_EVEN))` (`visualWeight ∈ [0.0000, 1.0000)`, âncora robusta P75) em `backend/src/main/java/com/cryptostocks/bubble/domain/BubbleScalePolicy.java`
- [ ] T027 [P] [US1] Definir portas de entrada `GetBubbleMapUseCase.java` e `GetBubbleAssetDetailUseCase.java` em `backend/src/main/java/com/cryptostocks/bubble/application/port/in/`
- [ ] T028 [US1] Implementar `BubbleMapQueryService.java` (`@Transactional(readOnly = true)`, estado padrão `CRYPTO`/`24H`/`PRICE_CHANGE`/`1-100`, leitura em `bb_bubble_snapshot`, cálculo de `visualWeight` via `BubbleScalePolicy`, moeda invariante `USD`/`BRL` conforme `data-model.md` `bb_bubble_snapshot.currency`, erro isolado `MarketUnavailable` e texto obrigatório `nonAdvisoryNotice`) em `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleMapQueryService.java`
- [ ] T029 [P] [US1] Implementar `BubbleAssetDetailService.java` (`@Transactional(readOnly = true)`, projeção das 4 janelas `performanceByTimeframe`, resolução de `deepLink` `RADAR_INLINE_CHART`/`STOCKS_DETAIL`/`NONE`, frescor 30m e `nonAdvisoryNotice`) em `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleAssetDetailService.java`
- [ ] T030 [P] [US1] Criar DTOs `record` imutáveis com `@Valid` (regex de ticker `^[A-Z0-9][A-Z0-9.\-]{0,15}$`, serialização decimal plana `WRITE_BIGDECIMAL_AS_PLAIN` conforme `contracts/openapi.yaml`) em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/web/dto/` (`BubbleMapResponseDto.java`, `BubbleAssetDetailResponseDto.java`, `BubbleAssetItemDto.java`, `MarketSessionInfoDto.java`, `FreshnessMetadataDto.java`, `ScaleSummaryDto.java`, `DeepLinkTargetDto.java`, `RankRangeOptionDto.java`, `TimeframePerformanceDto.java`) e `BubbleWebMapper.java` em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/web/BubbleWebMapper.java`
- [ ] T031 [US1] Implementar `BubbleMapController.java` (`GET /api/v1/bubble/map` com `ETag`, `If-None-Match` → `304`, `Cache-Control: public, max-age=60, stale-while-revalidate=1740`, `@Valid`, propagação `OwnerContextPort`) e `BubbleAssetDetailController.java` (`GET /api/v1/bubble/assets/{market}/{symbol}` com `ETag`/`304` e validação estrita) em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/web/`
- [ ] T032 [P] [US1] Implementar formatação exata a partir de `DecimalString` (zero ponto flutuante binário; `USD` para Cripto/EUA e `BRL` para B3; abreviações `Mi`/`Bi`/`Tri`; sinal explícito `+`/`−`/`0,0%`; escala adaptativa até 8 casas) em `frontend/src/features/bubble/model/bubbleFormatters.ts` e mapeamento `visualWeight` → raios `[rMin, rMax]` com empacotamento `<= 62%` em `frontend/src/features/bubble/model/bubbleCanvasLayout.ts`
- [ ] T033 [P] [US1] Implementar hooks TanStack Query 5 (`useBubbleMapQuery`, `useBubbleAssetDetailQuery`) com propagação de `AbortSignal` em `frontend/src/features/bubble/api/useBubbleQueries.ts`
- [ ] T034 [P] [US1] Implementar renderizador `d3-force@3.0.1` em `<canvas>` 2D High-DPI (`role="region"` com `aria-label`, legenda numérica divergente `--sem-down` → neutro → `--sem-up`, pré-aquecimento 60 ticks, `forceCollide(r+3)` + clamping de fronteiras, ticker + valor em `JetBrains Mono` ajustado com `ctx.measureText`, hit-testing clique/toque e estado `loading` via `skeleton-reveal`) em `frontend/src/features/bubble/components/BubbleCanvas.tsx` e camada acessível focável por teclado/leitor de tela (`role="listbox"`, `Tab`/`Enter`/`Space`) em `frontend/src/features/bubble/components/BubbleAccessibleOverlay.tsx`
- [ ] T035 [P] [US1] Implementar painel de inspeção de bolha (`panel-reveal`, preço/market cap/4 janelas em `JetBrains Mono tabular-nums`, atalho 1 clique para `QuickChartModal` de `002` em Cripto e `/stocks/ticker/:symbol` de `004` em EUA, `StaleDataBadge`, `NonAdvisoryNotice` e fechamento por `ESC` preservando filtros) em `frontend/src/features/bubble/components/BubbleDetailDrawer.tsx` e estado de erro amigável isolado por mercado com botão `Tentar novamente` (mantendo troca para demais mercados) em `frontend/src/features/bubble/components/BubbleErrorState.tsx`
- [ ] T036 [US1] Montar página principal `BubblePage.tsx` (visão padrão `CRYPTO`/`24H`/`PRICE_CHANGE`/`1-100`, seletor de mercado `Cripto Top 250 | EUA Top 200 | B3 Top 100` com `tabs-sliding`, legenda numérica, `NonAdvisoryNotice`, `BubbleCanvas`, `BubbleDetailDrawer` e `BubbleErrorState`) em `frontend/src/features/bubble/pages/BubblePage.tsx` e registrar rota lazy `/bubble` em `frontend/src/app/router.tsx`

**Checkpoint**: User Story 1 (MVP) 100% funcional e testável de forma independente nos 3 mercados.

---

## Phase 4: User Story 2 — Controles Analíticos de Janela Temporal, Métrica de Tamanho e Faixas de Ranking (Priority: P2)

**Goal**: Habilitar paridade integral dos controles analíticos nos três mercados: 4 janelas temporais (`1h`, `24h`, `1w`, `1m`), 3 métricas mutuamente exclusivas de dimensionamento (`Variação de Preço %`, `Capitalização de Mercado`, `Variação de Market Cap` incluindo fallback limpo para `mcap_delta = null`), faixas de ranking em blocos de 100 (incluindo faixa parcial `Top 201–250` e auto-clamping seguro para `Top 1–100`) e cancelamento determinístico de trocas rápidas via `AbortController`.

**Independent Test**: Alternar todas as 4 janelas, 3 métricas e faixas (`1-100`, `101-200`, `201-300` em Cripto = 50 ativos reais), trocar de `Cripto 201-300` para `B3` comprovando auto-clamping para `1-100` preservando janela/métrica, e disparar 6 trocas consecutivas em <3s com latência invertida garantindo estabilização exclusiva na última seleção (`SC-006`).

### Testes da User Story 2 ⚠️

> **NOTE**: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação.

- [ ] T037 [P] [US2] Criar testes unitários validando cálculo exato das 4 janelas (`1h`, `24h`, `1w`, `1m`) da B3, derivação proporcional de `mcap_delta_*` em `BigDecimal` e fallback seguro quando `bb_b3_quote_snapshot.market_cap_brl` é `null` em `backend/src/test/java/com/cryptostocks/bubble/domain/BubbleDeltaCalculatorTest.java`
- [ ] T038 [P] [US2] Criar testes frontend de condições de corrida em 6 trocas rápidas consecutivas (< 3s) com respostas invertidas, cancelamento via `AbortController`, guarda monotônica de seleção, exibição de faixa parcial (`Top 201–250`) e auto-clamping (`SC-006`) em `frontend/src/features/bubble/__tests__/BubblePage.raceCondition.test.tsx`

### Implementação da User Story 2

- [ ] T039 [P] [US2] Estender `BubbleScalePolicy.java` em `backend/src/main/java/com/cryptostocks/bubble/domain/BubbleScalePolicy.java` para suportar as 3 métricas mutuamente exclusivas (`PRICE_CHANGE`, `MARKET_CAP` com dupla raiz quadrada `sqrt(sqrt(v))` em `BigDecimal`, e `MARKET_CAP_CHANGE` com piso `visualWeight = 0.0000` e `marketCapChangeAvailable = false` quando `data-model.md` `bb_bubble_snapshot.mcap_delta_1h`/`mcap_delta_24h`/`mcap_delta_1w`/`mcap_delta_1m` estiverem ausentes)
- [ ] T040 [US2] Implementar paginação por faixas de ranking (`1-100`, `101-200`, `201-300`), cálculo de `availableRankRanges`, sinalização exata de faixa parcial (`partialRange = true`, `actualCount = 50` em `CRYPTO 201-300` sem bolhas fictícias) e auto-clamping automático para `1-100` (`rankRangeClamped = true`, `clampReason = RANK_RANGE_EXCEEDS_MARKET_UNIVERSE`) preservando `timeframe` e `metric` em `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleMapQueryService.java`
- [ ] T041 [P] [US2] Implementar gerenciador de estado de filtros do Bubble, sincronização com query string de URL (preservando estado em navegação cruzada e retorno de `/stocks/ticker/:symbol`), normalização de auto-clamping e contador monotônico de seleção ativa em `frontend/src/features/bubble/model/bubbleState.ts`
- [ ] T042 [US2] Implementar barra de controles paritária `BubbleToolbar.tsx` com seletores `tabs-sliding` para mercado e janelas temporais (`1h`/`24h`/`1w`/`1m` mapeadas para `1H`/`24H`/`1W`/`1M`), `menu-dropdown` via React Portal para métrica de dimensionamento e faixas de ranking (exibindo contagem real `actualCount`/`totalUniverseCount` e aviso discreto de auto-clamping em `flex-wrap` sem cortes) em `frontend/src/features/bubble/components/BubbleToolbar.tsx`
- [ ] T043 [US2] Integrar `BubbleToolbar`, `bubbleState`, cancelamento determinístico via `AbortController` (descartando respostas obsoletas) e feedback não-destrutivo `aria-busy="true"` preservando as dimensões do canvas durante trocas rápidas em `frontend/src/features/bubble/pages/BubblePage.tsx`

**Checkpoint**: User Stories 1 e 2 funcionam de forma integrada e testável independentemente.

---

## Phase 5: User Story 3 — Comportamento de Pregão para Ações e Experiência Responsiva (Priority: P3)

**Goal**: Garantir comportamento rigoroso de pré-mercado, abertura de pregão, fins de semana e feriados assimétricos EUA vs. B3 (janela `1h` limpa e zerada em `0,0%` neutro sem banners de erro; `24h`/`1w`/`1m` ancorados em `referenceCloseAt`), expor `GET /api/v1/bubble/sessions` e a porta pública `MarketSessionStatusPort`, e entregar experiência responsiva Desktop/Mobile (retrato/paisagem sem rolagem horizontal, `Tela cheia` + `ESC`, fallback estático `prefers-reduced-motion` e alternância 1-clique `Bolhas / Tabela`).

**Independent Test**: Executar `MarketSessionEvaluatorTest` e `BubbleMapPreMarketIntegrationTest` com `Clock.fixed` validando abertura assimétrica, feriados exclusivos EUA vs. Brasil e guarda pós-abertura; consultar `GET /api/v1/bubble/sessions`; validar `BubbleCanvas.outlierAndMobile.test.tsx` em `1440×900`, `375×667` retrato e `667×375` paisagem, além de fullscreen/`ESC`, `prefers-reduced-motion` e alternância `Bolhas / Tabela`.

### Testes da User Story 3 ⚠️

> **NOTE**: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação.

- [ ] T044 [P] [US3] Criar testes unitários determinísticos (`Clock.fixed`) cobrindo fusos `UTC`/`America/New_York`/`America/Sao_Paulo`, DST, abertura assimétrica (`10:15 BRT` B3 aberta vs. `08:15 EST` EUA pré-mercado), feriados assimétricos (Thanksgiving EUA via `UsStocksBubbleSourcePort` vs. Consciência Negra BR via `bb_market_calendar_holiday`), fins de semana e guarda pós-abertura `awaitingOpeningData` (`09:31 ET` vs. `09:35 ET`) em `backend/src/test/java/com/cryptostocks/bubble/domain/MarketSessionEvaluatorTest.java`
- [ ] T045 [P] [US3] Criar teste de integração real (Testcontainers PG18 + TimescaleDB) validando fluxo fim-a-fim de pré-mercado `1H` zerado (`0.0000`, `direction: NEUTRAL`, `uniformSizingApplied: true` em `PRICE_CHANGE`, proporção de porte mantida em `MARKET_CAP`), `referenceCloseAt` em `24H`/`1W`/`1M` e auto-clamping (`SC-004`) em `backend/src/test/java/com/cryptostocks/bubble/integration/BubbleMapPreMarketIntegrationTest.java`
- [ ] T046 [P] [US3] Criar testes frontend validando outlier `+467%` dentro das fronteiras do canvas, renderização neutra `0,0%` em pré-mercado `1h`, responsividade Desktop `1440×900` e Mobile retrato `375×667` / paisagem `667×375` sem rolagem horizontal, fallback estático sob `prefers-reduced-motion`, `Tela cheia` (`ESC`) e alternância `Bolhas / Tabela` (`SC-004`, `SC-005`, `SC-007`) em `frontend/src/features/bubble/__tests__/BubbleCanvas.outlierAndMobile.test.tsx`

### Implementação da User Story 3

- [ ] T047 [P] [US3] Criar contrato público somente leitura `MarketSessionStatusPort.java` (`@NamedInterface("api")`, acíclico para consumidores downstream) em `backend/src/main/java/com/cryptostocks/bubble/api/MarketSessionStatusPort.java` e porta de entrada `GetMarketSessionsUseCase.java` em `backend/src/main/java/com/cryptostocks/bubble/application/port/in/GetMarketSessionsUseCase.java`
- [ ] T048 [US3] Implementar regras completas de zeragem `1H` em pré-mercado/fechado/feriado e guarda pós-abertura (`oneHourZeroed`, `awaitingOpeningData` quando `data-model.md` `bb_bubble_snapshot.captured_at < currentSessionOpenUtc`, `uniformSizingApplied = true` nas métricas de variação, preservação de porte em `MARKET_CAP` e exposição de `bb_bubble_snapshot.reference_close_at` em `24H`/`1W`/`1M`) em `backend/src/main/java/com/cryptostocks/bubble/domain/MarketSessionEvaluator.java`, integrando em `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleMapQueryService.java` e `backend/src/main/java/com/cryptostocks/bubble/application/service/BubbleAssetDetailService.java`
- [ ] T049 [US3] Implementar `MarketSessionQueryService.java` (implementando `GetMarketSessionsUseCase` e `MarketSessionStatusPort` sobre `CRYPTO` 24/7, `US_STOCKS` via `004` `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` e `B3` via `bb_market_calendar_holiday`) em `backend/src/main/java/com/cryptostocks/bubble/application/service/MarketSessionQueryService.java`, DTOs `MarketSessionsResponseDto.java` em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/web/dto/MarketSessionsResponseDto.java` e `MarketSessionController.java` (`GET /api/v1/bubble/sessions` com `ETag`, `Cache-Control: public, max-age=30, must-revalidate`) em `backend/src/main/java/com/cryptostocks/bubble/adapter/in/web/MarketSessionController.java`
- [ ] T050 [P] [US3] Adicionar `useBubbleSessionsQuery` em `frontend/src/features/bubble/api/useBubbleQueries.ts` e implementar `BubbleSessionBanner.tsx` (selo contextual discreto com `StatusMark-TS-TW`, `MarketSessionBadge`, `StaleDataBadge` e `tooltip` exibindo `holidayName` e `referenceCloseAt` em BRT/ISO UTC, zero banners de erro em pré-mercado ou mercado fechado) em `frontend/src/features/bubble/components/BubbleSessionBanner.tsx`
- [ ] T051 [P] [US3] Implementar visão alternativa acessível 1-clique `Bolhas / Tabela` (`DataTable<T>` / TanStack Table `8.21.3`) sobre os mesmos filtros ativos, com colunas numéricas alinhadas à direita em `JetBrains Mono tabular-nums`, ordenação com `icon-swap`, `overflow-x-auto` com 1ª coluna fixa no mobile e inspeção ao selecionar linha por clique ou teclado em `frontend/src/features/bubble/components/BubbleTableView.tsx`
- [ ] T052 [P] [US3] Implementar adaptação responsiva completa (`ResizeObserver`, `rMin` `22px` desktop / `18px` mobile, `min-h-[540px]` retrato / `min-h-[420px]` paisagem sem rolagem horizontal, preservação de filtros em rotação) e fallback determinístico estático sob `prefers-reduced-motion: reduce` em `frontend/src/features/bubble/components/BubbleCanvas.tsx`, além de layout bottom-sheet mobile em `frontend/src/features/bubble/components/BubbleDetailDrawer.tsx`
- [ ] T053 [US3] Integrar `BubbleSessionBanner`, alternância 1-clique `Bolhas / Tabela` (`BubbleTableView`) e botão `Tela cheia` (`Maximize2`/`Minimize2` com `icon-swap` e saída por tecla `ESC`) em `frontend/src/features/bubble/components/BubbleToolbar.tsx` e `frontend/src/features/bubble/pages/BubblePage.tsx`

**Checkpoint**: Todas as 3 User Stories (`US1`, `US2`, `US3`) estão completas e verificáveis de forma independente.

---

## Phase 6: Polish, Segurança, Arquitetura e Verificação Final (`G1`–`G8`)

**Purpose**: Endurecimento transversal de persistência TimescaleDB, segurança OWASP ASVS/anti-SSRF/rate-limit, verificação arquitetural Spring Modulith + ArchUnit, auditoria visual `DESIGN.md`/`impeccable`, supply chain (CVE/SBOM) e validação ponta a ponta do `quickstart.md`.

- [ ] T054 [P] Criar teste de integração real com Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18`) + Flyway `V050`–`V054` + `ddl-auto=validate` validando criação da hipertabela `bb_b3_quote_snapshot`, retenção de 60 dias, precisão `NUMERIC(20,8)` em micro-caps (`0.00000001`) e rejeição de `market = 'US_STOCKS'` pela restrição `CHECK (market = 'B3')` de `data-model.md` (`bb_market_calendar_holiday.market`) em `backend/src/test/java/com/cryptostocks/bubble/integration/BubblePersistenceIntegrationTest.java`
- [ ] T055 [P] Criar suíte de contrato REST e segurança OWASP ASVS (`MockMvc` + Spring Security Test: cabeçalhos CSP/`nosniff`/`DENY`/`Referrer-Policy`/`Permissions-Policy`, CORS allowlist, validação `@Valid` contra XSS/path traversal retornando `400`/`422` RFC 9457 sem stack trace, `ETag` `304 Not Modified`, Bucket4j `429` + `Retry-After` e erro isolado `503 UPSTREAM_UNAVAILABLE`) em `backend/src/test/java/com/cryptostocks/bubble/adapter/in/web/BubbleWebSecurityTest.java`
- [ ] T056 [P] Criar testes anti-SSRF (bloqueio de `http://`, redirecionamentos, IPs privados RFC1918 e `169.254.169.254`, allowlist estrita de domínios `brapi.dev`/`b3`/`yahoo`) e resiliência Resilience4j (`CircuitBreaker`, `Retry`, fallback Yahoo `.SA` e *stale-while-revalidate*) em `backend/src/test/java/com/cryptostocks/bubble/adapter/out/marketdata/B3OutboundSsrfTest.java`
- [ ] T057 [P] Criar teste arquitetural Spring Modulith `ApplicationModules.verify()` + ArchUnit `1.5.1` validando DAG acíclico (`allowedDependencies = {"shared", "radar :: api", "stocks :: api"}`), pureza de `com.cryptostocks.bubble.domain..` (zero Spring/JPA/Jackson/HTTP/`double`/`float`), zero `@Entity` em `adapter.in.web..` e uso obrigatório de `SafeHttpClientPort` em `adapter.out.marketdata..` em `backend/src/test/java/com/cryptostocks/bubble/BubbleArchitectureTest.java`
- [ ] T058 Executar revisão visual e auditoria `DESIGN.md` / `impeccable` em `frontend/src/features/bubble/` (7 estados interativos completos, contraste WCAG 2.1 AA Dark/Light, piso `>= 13px`, sentence case, zero violeta `OKLCH 270°–330°`, zero `dangerouslySetInnerHTML`, zero emojis como ícones, zero GSAP/Hugeicons) e confirmar `npx tsc --noEmit` + `npx vitest run src/features/bubble` com 0 erros
- [ ] T059 Executar verificação de cadeia de suprimentos (`OWASP Dependency-Check`, `CycloneDX SBOM` em `backend/pom.xml`, `npm audit --audit-level=high` em `frontend/package.json`) e validar todos os 5 cenários ponta a ponta descritos em `specs/005-bubble-heatmap/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup — `T001`–`T004`)**: Sem dependências locais (requer contratos upstream de `007 shared`, `002 radar :: api` e `004 stocks :: api` disponíveis no monorepo).
- **Phase 2 (Foundational — `T005`–`T023`)**: Depende de Phase 1 — **BLOQUEIA** todas as User Stories. Dentro da Phase 2: `T006` depende de `T005`; `T015` depende de `T014`; `T016` depende de `T013` e `T015`; `T021` depende de `T016`–`T020`; `T022` depende de `T021`.
- **Phase 3 (User Story 1 — `T024`–`T036`, P1 🎯 MVP)**: Depende apenas de Phase 2. Sem dependências em US2 ou US3.
- **Phase 4 (User Story 2 — `T037`–`T043`, P2)**: Depende de Phase 2 (estende `BubbleScalePolicy`, `BubbleMapQueryService` e `BubblePage` entregues na US1 sem quebrar sua testabilidade independente).
- **Phase 5 (User Story 3 — `T044`–`T053`, P3)**: Depende de Phase 2 (integra `MarketSessionEvaluator`, `BubbleSessionBanner`, `BubbleTableView`, responsividade e `Tela cheia` + `ESC` com US1/US2).
- **Phase 6 (Polish — `T054`–`T059`)**: Depende da conclusão de todas as User Stories desejadas (`US1`–`US3`).

### Within Each User Story

1. Testes da story (`T024`–`T025`, `T037`–`T038`, `T044`–`T046`) escritos primeiro e falhando antes da implementação.
2. Domínio e portas de entrada → Serviços de aplicação → DTOs e Controllers REST.
3. Formatadores/estado/hooks frontend → Componentes isolados (`BubbleCanvas`, `BubbleDetailDrawer`, `BubbleToolbar`, `BubbleSessionBanner`, `BubbleTableView`) → Composição em `BubblePage.tsx`.

---

## Parallel Examples

### Parallel Example: Phase 2 (Foundational)

```text
# Onda A — Migrações independentes e núcleo de domínio em paralelo:
T007 [P] V052__bubble_create_bubble_snapshot.sql
T008 [P] V053__bubble_create_market_calendar_holiday.sql (CHECK market = 'B3')
T009 [P] V054__bubble_create_refresh_run.sql
T010 [P] Enums/Value Objects/BubbleException em bubble/domain/
T011 [P] Modelos imutáveis BubbleAsset/MarketSessionState em bubble/domain/

# Onda B — Portas e adaptadores externos gratuitos em paralelo (após T010–T012):
T017 [P] CryptoRadarModuleAdapter + UsStocksModuleAdapter (0 chamadas externas)
T018 [P] BrapiListClientAdapter (1 chamada/ciclo Top 100 B3)
T019 [P] B3GetPortfolioDayAdapter + YahooSaBatchAdapter
T020 [P] BubbleDeltaCalculator (100% BigDecimal)
T023 [P] MarketSessionEvaluator base (Clock UTC)
```

### Parallel Example: User Story 1 (MVP)

```text
# Testes US1 em paralelo (TDD):
T024 [P] [US1] BubbleScalePolicyTest.java (+467%/+1000%/-90%, BigDecimal)
T025 [P] [US1] BubbleDetailDrawer.deepLink.test.tsx (1-clique Cripto/EUA/B3)

# Backend e Frontend independentes da US1 em paralelo:
T026 [P] [US1] BubbleScalePolicy.java
T027 [P] [US1] GetBubbleMapUseCase.java + GetBubbleAssetDetailUseCase.java
T030 [P] [US1] DTOs record + BubbleWebMapper.java
T032 [P] [US1] bubbleFormatters.ts + bubbleCanvasLayout.ts
T033 [P] [US1] useBubbleQueries.ts
T034 [P] [US1] BubbleCanvas.tsx + BubbleAccessibleOverlay.tsx
T035 [P] [US1] BubbleDetailDrawer.tsx + BubbleErrorState.tsx
```

### Parallel Example: User Story 2 & User Story 3

```text
# US2 — Testes e módulos independentes em paralelo:
T037 [P] [US2] BubbleDeltaCalculatorTest.java
T038 [P] [US2] BubblePage.raceCondition.test.tsx (AbortController, SC-006)
T039 [P] [US2] BubbleScalePolicy.java (3 métricas + mcap_delta null)
T041 [P] [US2] bubbleState.ts (URL sync + auto-clamping + contador monotônico)

# US3 — Testes e componentes de sessão/responsividade/a11y em paralelo:
T044 [P] [US3] MarketSessionEvaluatorTest.java (DST, feriados EUA vs B3)
T045 [P] [US3] BubbleMapPreMarketIntegrationTest.java (Testcontainers PG18)
T046 [P] [US3] BubbleCanvas.outlierAndMobile.test.tsx (Desktop/Mobile/ESC/Tabela)
T047 [P] [US3] MarketSessionStatusPort.java + GetMarketSessionsUseCase.java
T050 [P] [US3] BubbleSessionBanner.tsx (StatusMark-TS-TW, StaleDataBadge, tooltip)
T051 [P] [US3] BubbleTableView.tsx (alternância 1-clique Bolhas / Tabela)
T052 [P] [US3] BubbleCanvas.tsx + BubbleDetailDrawer.tsx (mobile + reduced-motion)
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir **Phase 1 (Setup)** (`T001`–`T004`) e **Phase 2 (Foundational)** (`T005`–`T023`).
2. Concluir **Phase 3 (User Story 1 — `T024`–`T036`)**.
3. **PARAR E VALIDAR**: Executar `BubbleScalePolicyTest`, `BubbleDetailDrawer.deepLink.test.tsx` e Cenário 1 + Cenário 3 do `quickstart.md` (visão padrão Cripto, troca EUA/B3 com moeda `USD`/`BRL`, compressão `+467%`, inspeção + atalho 1 clique, fallback `503` isolado).
4. Entregar/demonstrar o MVP funcional do módulo Bubble.

### Incremental Delivery

1. **Setup + Foundational** → Banco `V050`–`V054` (TimescaleDB + `CHECK (market = 'B3')`), ingestão gratuita B3 (`~2,3%` cota `brapi.dev`) e materialização 30m prontos.
2. **+ US1 (MVP)** → Mapa visual em bolhas multi-mercado + compressão de outliers + inspeção com atalhos 1 clique + erro isolado.
3. **+ US2** → Paridade completa das 4 janelas, 3 métricas de tamanho, faixas de ranking parciais/auto-clamping e cancelamento `AbortController` (`SC-006`).
4. **+ US3** → Máquina de estados independente de pregão/feriados EUA vs. B3, janela `1h` limpa em `0,0%`, `/api/v1/bubble/sessions`, `MarketSessionStatusPort`, responsividade Desktop/Mobile, `Tela cheia` + `ESC`, `prefers-reduced-motion` e alternância `Bolhas / Tabela`.
5. **+ Phase 6 (Polish)** → Pirâmide completa `G1`–`G8` (Testcontainers, OWASP/Bucket4j/anti-SSRF, Spring Modulith/ArchUnit, auditoria `DESIGN.md`, CVE/SBOM e validação `quickstart.md`).

---

## Summary & Traceability

- **Total de tarefas**: **59** (`T001`–`T059`)
- **Distribuição por fase**:
  - Phase 1 (Setup): **4** tarefas (`T001`–`T004`, 3 `[P]`)
  - Phase 2 (Foundational): **19** tarefas (`T005`–`T023`, 13 `[P]`)
  - Phase 3 (US1 — P1 🎯 MVP): **13** tarefas (`T024`–`T036`, 10 `[P]`)
  - Phase 4 (US2 — P2): **7** tarefas (`T037`–`T043`, 4 `[P]`)
  - Phase 5 (US3 — P3): **10** tarefas (`T044`–`T053`, 7 `[P]`)
  - Phase 6 (Polish & Verificação `G1`–`G8`): **6** tarefas (`T054`–`T059`, 4 `[P]`)
- **Oportunidades paralelas (`[P]`)**: **41** tarefas paralelizáveis
- **Cobertura de campos restritos (`data-model.md`)**: 56/56 colunas das 5 tabelas `bb_*` citadas explicitamente em `T005`–`T009`, `T011`, `T014`, `T020`, `T021`, `T028`, `T039`, `T048` e `T054`
