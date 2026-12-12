# Tasks: Análise Técnica Diária Automatizada (Cripto & Ações Americanas)

**Input**: Documentos de design em `specs/006-analise-tecnica-auto/` (`plan.md`, `spec.md`, `data-model.md`, `research.md`, `quickstart.md`, `contracts/openapi.yaml`, `contracts/modulith-api.md`), `DESIGN.md` e `.specify/memory/constitution.md`

**Prerequisites**: `plan.md` (obrigatório), `spec.md` (obrigatório), `data-model.md`, `research.md`, `quickstart.md`, `contracts/openapi.yaml`, `contracts/modulith-api.md`; módulos upstream `007` (`shared` com `AiAnalysisPort`, `OwnerContextPort`, `TextSanitizerPort`, `Clock` UTC), `002` (`radar :: api` — `CryptoMarketDataPort`) e `004` (`stocks :: api` — `UsStocksMarketDataPort`)

**Tests**: Incluídos conforme exigência da Constituição (Gate `G7` — pirâmide completa: unitários puros `BigDecimal`, integração real Testcontainers PostgreSQL 18 + Flyway `V060`–`V063`, contrato REST & segurança `MockMvc`/Spring Security, arquiteturais `ApplicationModules.verify()` + `ArchUnit 1.5.1`, e frontend `tsc --noEmit` + `Vitest 5.1.2` + Testing Library) e `specs/006-analise-tecnica-auto/quickstart.md`.

**Organization**: Tarefas agrupadas por User Story em ordem de prioridade (`US1` P1 MVP → `US2` P2 → `US3` P3) para permitir implementação, teste e entrega independentes de cada incremento.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode executar em paralelo (arquivos distintos, sem dependência de tarefa incompleta)
- **[Story]**: Identifica a User Story atendida (`US1`, `US2`, `US3`) — usado exclusivamente nas fases de User Story
- Toda tarefa referencia caminhos exatos de arquivos do repositório (`backend/...`, `frontend/...`, `specs/...`)

## Path Conventions

- **Backend (Monólito Modular Java 25 / Spring Boot 4.1.3 / Spring Modulith 2.1.2)**: `backend/src/main/java/com/cryptostocks/technicalanalysis/`, `backend/src/main/resources/db/migration/`, `backend/src/test/java/com/cryptostocks/technicalanalysis/`
- **Frontend (React 19.3.1 / TypeScript 7.0.2 / Vite 8.4.0 / Tailwind CSS 4.3.5)**: `frontend/src/features/technical-analysis/`, `frontend/src/shared/`

---

## Phase 1: Setup (Infraestrutura do Módulo e Pré-Requisitos Upstream)

**Purpose**: Inicializar fronteiras do módulo `technicalanalysis`, confirmar pré-requisitos upstream (`007`, `002`, `004`), dependências Maven/NPM, caches/resiliência e utilitários/tipos base do frontend segundo `DESIGN.md`.

- [ ] T001 Verificar pré-requisitos upstream no monólito modular (`007` núcleo `shared` com `AiAnalysisPort`/`OwnerContextPort`/`TextSanitizerPort`/`Clock` UTC, `002` `radar :: api` com `CryptoMarketDataPort`, `004` `stocks :: api` com `UsStocksMarketDataPort`) e declarar/confirmar dependências de `006` (`Spring Modulith 2.1.2`, `Spring AI 2.0.2`, `Caffeine 3.3.1`, `Resilience4j 2.4.0`, `Bucket4j 8.22.0`, `OWASP Java HTML Sanitizer 20261110.1`, `Flyway 13.13.0`, `Testcontainers 2.0.5`, `ArchUnit 1.5.1`, sem acoplamento a `org.ta4j` em `domain`) em `backend/pom.xml`
- [ ] T002 [P] Declarar o módulo Spring Modulith `@ApplicationModule(displayName = "Technical Analysis", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})` em `backend/src/main/java/com/cryptostocks/technicalanalysis/package-info.java` e a interface pública `@NamedInterface("api")` em `backend/src/main/java/com/cryptostocks/technicalanalysis/api/package-info.java` conforme `specs/006-analise-tecnica-auto/contracts/modulith-api.md`
- [ ] T003 [P] Configurar caches L1 Caffeine via Spring Cache (`ta-latest-batch` 10m/10, `ta-analyses-facets` 30m/10, `ta-analysis-detail` 15m/500, `ta-analysis-chart` 15m/300, chaves `String`, pronto para Redis), instâncias Resilience4j (`CircuitBreaker`, `TimeLimiter` 12s, `Bulkhead`) e políticas Bucket4j (Read Tier `120 req/min`; AI Tier cache-miss `3 req/min` e `15 req/hora`) para o módulo `technicalanalysis` em `backend/src/main/resources/application.yml`
- [ ] T004 [P] Estruturar o diretório da feature `frontend/src/features/technical-analysis/` e validar/provisionar dependências de `DESIGN.md` em `frontend/package.json` (`lightweight-charts@^5.3.0`, `@tanstack/react-table@^8.21.3`, `@tanstack/react-query@^5.108.4`, `lucide-react@1.82.0`, `motion@14.14.0`, zero GSAP/Hugeicons), receitas `transitions.dev` (`tabs-sliding`, `menu-dropdown`, `modal`, `panel-reveal`, `tooltip`, `skeleton-reveal`, `input-clear-dissolve`, `checkbox-check`, `icon-swap`, `thinking-states`, `streaming-text`, `banner-stacking`) em `frontend/src/shared/motion/` e componentes copy-owned `reactbits.dev` (`SpotlightCard-TS-TW`, `DecryptedText-TS-TW`, `StatusMark-TS-TW`, `Counter-TS-TW`) em `frontend/src/shared/components/reactbits/`
- [ ] T005 [P] Criar tipos TypeScript estritos (`strict: true`, zero `any`, `DecimalString` como `string`) sincronizados com `specs/006-analise-tecnica-auto/contracts/openapi.yaml` em `frontend/src/features/technical-analysis/types/technicalAnalysis.types.ts` e utilitário puro de formatação adaptativa `USD` (`>= 1.00` 2 casas; `0.01–0.9999` 4 casas; `< 0.01` até 8 casas sem aritmética binária) em `frontend/src/features/technical-analysis/utils/formatUsdPrice.ts`

---

## Phase 2: Foundational (Migrações Flyway, Contratos Públicos, Domínio Puro `BigDecimal` e Adaptadores Base)

**Purpose**: Construir o esquema PostgreSQL (`V060`–`V063`), a API pública Spring Modulith, o motor determinístico puro em `BigDecimal`, o gerador determinístico/guardrail não-consultivo e os adaptadores hexagonais de persistência, Modulith e IA.

**⚠️ CRITICAL**: Nenhum trabalho de User Story (`Phase 3`–`Phase 5`) pode iniciar até a conclusão desta fase.

- [ ] T006 Criar migração Flyway `backend/src/main/resources/db/migration/V060__ta_create_daily_batch.sql` definindo a tabela `ta_daily_batch` com todas as restrições canônicas de `specs/006-analise-tecnica-auto/data-model.md` (`ta_daily_batch.id`, `ta_daily_batch.market`, `ta_daily_batch.analysis_date`, `ta_daily_batch.source_ohlcv_close_date`, `ta_daily_batch.status`, `ta_daily_batch.expected_universe_count`, `ta_daily_batch.analyzed_count`, `ta_daily_batch.started_at`, `ta_daily_batch.published_at`, `ta_daily_batch.superseded_at`, `ta_daily_batch.failure_reason`, `ta_daily_batch.version`), `UNIQUE (id, market)`, invariantes `CHECK` de máquina de estados e índices únicos parciais `uq_ta_daily_batch_one_published_per_market` e `uq_ta_daily_batch_single_processing_per_market`
- [ ] T007 Criar migração Flyway `backend/src/main/resources/db/migration/V061__ta_create_asset_analysis.sql` definindo `ta_asset_analysis` com todas as restrições canônicas de `specs/006-analise-tecnica-auto/data-model.md` (`ta_asset_analysis.id`, `ta_asset_analysis.batch_id`, `ta_asset_analysis.market`, `ta_asset_analysis.universe_rank`, `ta_asset_analysis.ticker`, `ta_asset_analysis.asset_name`, `ta_asset_analysis.reference_price`, `ta_asset_analysis.sma_20`, `ta_asset_analysis.sma_50`, `ta_asset_analysis.sentiment`, `ta_asset_analysis.sentiment_rationale`, `ta_asset_analysis.pattern_code`, `ta_asset_analysis.pattern_label`, `ta_asset_analysis.pattern_probability`, `ta_asset_analysis.pattern_stage`, `ta_asset_analysis.stage_rationale`, `ta_asset_analysis.chart_geometry`, `ta_asset_analysis.commentary_text`, `ta_asset_analysis.commentary_source`, `ta_asset_analysis.commentary_generated_at`, `ta_asset_analysis.analysis_date`, `ta_asset_analysis.created_at`, `ta_asset_analysis.version`), FK composta `(batch_id, market)` interna (zero FK cross-module), `UNIQUE (batch_id, ticker)`, constraints `chk_ta_pattern_consistency` e `chk_ta_commentary_consistency`, e índices compostos/funcionais de filtro e busca
- [ ] T008 Criar migração Flyway `backend/src/main/resources/db/migration/V062__ta_create_key_region.sql` definindo `ta_key_region` com todas as restrições canônicas de `specs/006-analise-tecnica-auto/data-model.md` (`ta_key_region.id`, `ta_key_region.analysis_id`, `ta_key_region.region_type`, `ta_key_region.price_level`, `ta_key_region.label`, `ta_key_region.contextual_role`, `ta_key_region.touch_count`, `ta_key_region.strength_score`, `ta_key_region.display_order`), `UNIQUE (analysis_id, display_order)` e índice `idx_ta_key_region_analysis`
- [ ] T009 Criar migração Flyway `backend/src/main/resources/db/migration/V063__ta_grants_and_retention_indexes.sql` concedendo privilégios mínimos DML (`SELECT, INSERT, UPDATE, DELETE`, sem DDL) ao papel de runtime `app_user` (`NOBYPASSRLS`) e criando o índice de retenção `idx_ta_daily_batch_cleanup` em `ta_daily_batch` conforme `specs/006-analise-tecnica-auto/data-model.md`
- [ ] T010 [P] Implementar o contrato público nomeado de `technicalanalysis` (`TechnicalAnalysisMarket`, `TechnicalAnalysisBatchSummaryPort`, `PublishedBatchSummary` e `TechnicalAnalysisBatchPublishedEvent`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/api/TechnicalAnalysisMarket.java`, `backend/src/main/java/com/cryptostocks/technicalanalysis/api/TechnicalAnalysisBatchSummaryPort.java`, `backend/src/main/java/com/cryptostocks/technicalanalysis/api/PublishedBatchSummary.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/api/TechnicalAnalysisBatchPublishedEvent.java` conforme `specs/006-analise-tecnica-auto/contracts/modulith-api.md`
- [ ] T011 [P] Implementar enums e value objects puros de domínio (Java 25 sem Spring/JPA/HTTP/Jackson e zero `double`/`float`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/model/BatchStatus.java`, `Sentiment.java`, `ChartPatternCode.java`, `PatternStage.java`, `KeyRegionType.java`, `CommentarySource.java`, `OhlcvBar.java` e `ChartGeometry.java`, aderentes aos valores canônicos de `specs/006-analise-tecnica-auto/data-model.md` (`DailyBatch.status`, `AssetAnalysis.sentiment`, `AssetAnalysis.patternCode`, `AssetAnalysis.patternStage`, `KeyRegion.regionType`, `AssetAnalysis.commentarySource`, `AssetAnalysis.chartGeometry`)
- [ ] T012 [P] Implementar entidades de domínio imutáveis com validação de invariantes em construtor (`DailyBatch`, `AssetAnalysis`, `KeyRegion`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/model/DailyBatch.java`, `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/model/AssetAnalysis.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/model/KeyRegion.java`, enforçando as restrições canônicas de `specs/006-analise-tecnica-auto/data-model.md` (`DailyBatch.id`, `DailyBatch.market`, `DailyBatch.analysisDate`, `DailyBatch.sourceOhlcvCloseDate`, `DailyBatch.expectedUniverseCount`, `DailyBatch.analyzedCount`, `DailyBatch.startedAt`, `DailyBatch.publishedAt`, `DailyBatch.supersededAt`, `DailyBatch.failureReason`; `AssetAnalysis.id`, `AssetAnalysis.batchId`, `AssetAnalysis.market`, `AssetAnalysis.universeRank`, `AssetAnalysis.ticker`, `AssetAnalysis.assetName`, `AssetAnalysis.referencePrice`, `AssetAnalysis.sma20`, `AssetAnalysis.sma50`, `AssetAnalysis.sentimentRationale`, `AssetAnalysis.patternLabel`, `AssetAnalysis.patternProbability`, `AssetAnalysis.stageRationale`, `AssetAnalysis.commentaryText`, `AssetAnalysis.commentaryGeneratedAt`, `AssetAnalysis.analysisDate`, `AssetAnalysis.createdAt`; `KeyRegion.id`, `KeyRegion.analysisId`, `KeyRegion.priceLevel`, `KeyRegion.label`, `KeyRegion.contextualRole`, `KeyRegion.touchCount`, `KeyRegion.strengthScore`, `KeyRegion.displayOrder`)
- [ ] T013 [P] Implementar `SmaSentimentCalculator` em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/SmaSentimentCalculator.java` usando exclusivamente Java 25 puro + `BigDecimal` (`MathContext(20, RoundingMode.HALF_EVEN)`, zero `org.ta4j` em `domain`) para calcular `SMA(20)`, `SMA(50)` e inclinação de 5 períodos (`slope5`), classificar `BULLISH`/`NEUTRO`/`BEARISH` (incluindo fallback `NEUTRO` com `< 50` candles) e gerar `AssetAnalysis.sentimentRationale` em PT-BR ancorado nos valores exatos (`specs/006-analise-tecnica-auto/data-model.md`: `ta_asset_analysis.sma_20`, `ta_asset_analysis.sma_50`, `ta_asset_analysis.sentiment`, `ta_asset_analysis.sentiment_rationale`)
- [ ] T014 [P] Implementar `SwingPivotDetector` e `KeyRegionExtractor` em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/SwingPivotDetector.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/KeyRegionExtractor.java` identificando fractais `N = 5` em `BigDecimal` (sem *look-ahead bias*), agrupando clusters horizontais em `±1.5%`, detectando inversão de polaridade (*role reversal*) e gerando entre 2 e 6 níveis ordenados em `KeyRegion` (`specs/006-analise-tecnica-auto/data-model.md`: `ta_key_region.region_type`, `ta_key_region.price_level`, `ta_key_region.label`, `ta_key_region.contextual_role`, `ta_key_region.touch_count`, `ta_key_region.strength_score`, `ta_key_region.display_order`)
- [ ] T015 [P] Implementar `ChartPatternDetector` e `PatternStageClassifier` em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/ChartPatternDetector.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/PatternStageClassifier.java` com regressão linear por mínimos quadrados exatos em `BigDecimal`, avaliação do catálogo fechado (`CANAL_DE_ALTA`, `CANAL_DE_BAIXA`, `FUNDO_DUPLO`, `TOPO_DUPLO`, `TRIANGULO_ASCENDENTE`, `TRIANGULO_DESCENDENTE`, `TRIANGULO_SIMETRICO`, `OCO`, `OCOI`, `BANDEIRA_DE_ALTA`, `BANDEIRA_DE_BAIXA` ou `NENHUM`), probabilidade determinística ponderada limitada a `[55.00, 92.00]` (`NULL` quando `NENHUM`), classificação de estágio (`EMERGENTE`, `ROMPIMENTO`, `RETESTE`, `HISTORICO`), `stageRationale` PT-BR e envelope `ChartGeometry` (`specs/006-analise-tecnica-auto/data-model.md`: `ta_asset_analysis.pattern_code`, `ta_asset_analysis.pattern_label`, `ta_asset_analysis.pattern_probability`, `ta_asset_analysis.pattern_stage`, `ta_asset_analysis.stage_rationale`, `ta_asset_analysis.chart_geometry`)
- [ ] T016 [P] Implementar `DeterministicCommentaryGenerator` e `NonAdvisoryGuardrail` em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/DeterministicCommentaryGenerator.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/NonAdvisoryGuardrail.java` produzindo comentários estruturados em PT-BR 100% ancorados nos números reais de `AssetAnalysis`/`KeyRegion` (zero valores inventados, tratando também `Padrão Gráfico = Nenhum`) e bloqueando deterministicamente qualquer expressão imperativa de compra, venda ou recomendação de investimento (`FR-017`, Gate `G8`)
- [ ] T017 Implementar o orquestrador de domínio puro `TechnicalAnalysisBatchEngine` em `backend/src/main/java/com/cryptostocks/technicalanalysis/domain/service/TechnicalAnalysisBatchEngine.java` integrando `SmaSentimentCalculator`, `SwingPivotDetector`, `KeyRegionExtractor`, `ChartPatternDetector` e `PatternStageClassifier` em passada determinística única por ativo com garantia estrita de `Padrão Gráfico = Nenhum` (`FR-005`)
- [ ] T018 [P] Definir portas hexagonais de saída `TechnicalAnalysisBatchRepositoryPort`, `AssetAnalysisRepositoryPort`, `MarketOhlcvProviderPort`, `UsMarketCalendarPort` e `TechnicalCommentaryAiPort` em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/out/TechnicalAnalysisBatchRepositoryPort.java`, `AssetAnalysisRepositoryPort.java`, `MarketOhlcvProviderPort.java`, `UsMarketCalendarPort.java` e `TechnicalCommentaryAiPort.java`
- [ ] T019 [P] Implementar camada de persistência JPA (`TaDailyBatchJpaEntity`, `TaAssetAnalysisJpaEntity`, `TaKeyRegionJpaEntity`, `TaDailyBatchSpringRepository`, `TaAssetAnalysisSpringRepository`, `TaPersistenceMapper`, `TaPersistenceAdapter`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/persistence/`, mapeando 1-a-1 `ta_daily_batch`, `ta_asset_analysis` (`chart_geometry` JSONB com strings decimais exatas e `@Version` em `ta_daily_batch.version` / `ta_asset_analysis.version`) e `ta_key_region` conforme `specs/006-analise-tecnica-auto/data-model.md`, incluindo advisory lock PostgreSQL (`pg_try_advisory_lock`) e promoção atômica `PUBLISHED → SUPERSEDED` + `PROCESSING → PUBLISHED`
- [ ] T020 [P] Implementar adaptadores Anti-Corrupção Spring Modulith `RadarCryptoMarketDataAdapter` (consumindo `com.cryptostocks.radar.api.CryptoMarketDataPort` de `002`) e `StocksUsMarketDataAdapter` (consumindo `com.cryptostocks.stocks.api.UsStocksMarketDataPort` de `004` para OHLCV e calendário oficial NYSE/Nasdaq) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/modulith/RadarCryptoMarketDataAdapter.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/modulith/StocksUsMarketDataAdapter.java` (zero chamadas HTTP externas diretas)
- [ ] T021 [P] Implementar `SpringAiCommentaryAdapter` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/ai/SpringAiCommentaryAdapter.java` delegando exclusivamente para `com.cryptostocks.shared.port.AiAnalysisPort#synthesizeGroundedText` com Resilience4j (`CircuitBreaker`, `TimeLimiter`, `Bulkhead`), payload `groundedFactsJson` estritamente ancorado no lote e tratamento exaustivo de `Generated` e `UnavailableFallbackRequired`
- [ ] T022 [P] Implementar testes unitários puros de domínio (`SmaSentimentCalculatorTest`, `SwingPivotAndKeyRegionTest`, `ChartPatternAndStageDetectorTest`, `DeterministicCommentaryAndGuardrailTest`, `TechnicalAnalysisBatchEngineTest`) em `backend/src/test/java/com/cryptostocks/technicalanalysis/domain/`, cobrindo precisão `BigDecimal`, `< 50` candles (`NEUTRO`), `Padrão Gráfico = Nenhum` sem probabilidade artificial, faixa `[55.00, 92.00]`, estágios `EMERGENTE`/`ROMPIMENTO`/`RETESTE`/`HISTORICO`, *role reversal*, bloqueio de linguagem imperativa e fallback determinístico sem valores inventados

**Checkpoint**: Fundação pronta — `V060`–`V063`, motor determinístico `BigDecimal`, adaptadores Modulith/JPA/AI e suíte unitária de domínio verdes; implementação das User Stories pode avançar.

---

## Phase 3: User Story 1 - Consulta Diária Automatizada de Análises Técnicas com Tooltips Explicativos (Priority: P1) 🎯 MVP

**Goal**: Gerar diariamente às `07:00 BRT` (com publicação atômica preservando o último lote válido pré-07:00 e em fins de semana/feriados EUA) análises determinísticas para Top 250 Cripto (24/7) e Top 200 Ações EUA (dias úteis) e exibir em duas abas isoladas uma tabela padronizada de 6 colunas com tooltips explicativos acessíveis de `Sentimento` e `Estágio do Padrão` e tratamento limpo de `Padrão Gráfico = Nenhum`.

**Independent Test**: Abrir `/technical-analysis` após execução do lote diário, alternar entre as abas `Cripto` e `Ações Americanas (Stocks)`, verificar exatamente 6 colunas sem mistura de mercados, acionar tooltips de `Sentimento` e `Estágio do Padrão` por mouse/teclado/toque, validar linhas com `Padrão Gráfico = Nenhum` (`—` sem probabilidade artificial) e comprovar em integração Testcontainers a visibilidade ininterrupta do último lote válido antes das 07:00, durante `PROCESSING` e em dias sem pregão nos EUA.

### Implementation & Tests for User Story 1

- [ ] T023 [P] [US1] Definir portas de entrada `RunDailyBatchUseCase` e `GetLatestBatchUseCase` em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/RunDailyBatchUseCase.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/GetLatestBatchUseCase.java`
- [ ] T024 [US1] Implementar `DailyBatchGenerationService` (incluindo `TechnicalAnalysisBatchSummaryPort`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/service/DailyBatchGenerationService.java`, orquestrando `pg_try_advisory_lock` por mercado, verificação de calendário `UsMarketCalendarPort` e guarda `latestSourceCloseDate > currentPublished.sourceOhlcvCloseDate` (`specs/006-analise-tecnica-auto/data-model.md`: `ta_daily_batch.source_ohlcv_close_date`, `ta_daily_batch.status`, `ta_daily_batch.expected_universe_count`, `ta_daily_batch.analyzed_count`, `ta_daily_batch.published_at`, `ta_daily_batch.superseded_at`, `ta_daily_batch.failure_reason`), cobertura mínima `>= 90%`, troca atômica `SUPERSEDED` + `PUBLISHED` em transação curta, invalidação de caches `ta-latest-batch`/`ta-analyses-facets`/`ta-analysis-detail`/`ta-analysis-chart` em `afterCommit`, publicação de `TechnicalAnalysisBatchPublishedEvent` e limpeza de lotes expirados (`> 7 dias`)
- [ ] T025 [US1] Implementar `DailyTechnicalAnalysisScheduler` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/scheduler/DailyTechnicalAnalysisScheduler.java` disparando às `07:00 BRT` (`America/Sao_Paulo`, via `Clock` UTC injetável de `shared`) com janelas de recuperação controlada às `07:30`/`08:00 BRT` quando o lote do dia ainda não foi publicado e listener opcional `@ApplicationModuleListener` para telemetria de `UsStocksDailyOhlcvClosedEvent` conforme `specs/006-analise-tecnica-auto/contracts/modulith-api.md`
- [ ] T026 [P] [US1] Criar DTOs `record` imutáveis de lote e linha de tabela (`LatestBatchesResponse`, `BatchSummaryDto`, `PatternFacetDto`, `AssetAnalysisRowDto`, `TechnicalAnalysisWebMapper`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/dto/` alinhados a `specs/006-analise-tecnica-auto/contracts/openapi.yaml` (`DecimalString` sem notação científica, `currency: "USD"`, `dataStatus`, `statusNotice`, `availablePatterns` e `nonAdvisoryDisclaimer` obrigatório)
- [ ] T027 [US1] Implementar leitura do lote `PUBLISHED` mais recente (`getLatestPublishedBatches`) e listagem base por mercado em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/service/TechnicalAnalysisQueryService.java` (`@Transactional(readOnly = true)`, `@Cacheable("ta-latest-batch")` e `@Cacheable("ta-analyses-facets")`, computando `FRESH`, `PREVIOUS_VALID_BATCH` ou `NON_TRADING_DAY_PRESERVED` via `Clock` UTC e `ZoneId`)
- [ ] T028 [US1] Implementar endpoint `GET /api/v1/technical-analysis/batches/latest` e rota base `GET /api/v1/technical-analysis/analyses` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/TechnicalAnalysisController.java` (controller enxuto com `@Valid`, injeção por construtor, cabeçalhos OWASP ASVS L2 e erros RFC 9457 `ProblemDetail`)
- [ ] T029 [P] [US1] Implementar cliente REST (`fetchLatestBatches`, `fetchAnalyses`) e hooks TanStack Query 5 (`useLatestBatchesQuery`, `useAnalysesQuery` com `AbortSignal` e `keepPreviousData`) em `frontend/src/features/technical-analysis/api/technicalAnalysisApi.ts` e `frontend/src/features/technical-analysis/api/technicalAnalysisQueries.ts`
- [ ] T030 [P] [US1] Implementar `TaTooltipBadge` em `frontend/src/features/technical-analysis/components/TaTooltipBadge.tsx` usando a receita `tooltip` (`frontend/src/shared/motion/`) via React Portal (`position: fixed`), suporte simultâneo a hover, foco por teclado (`focus-visible`, `aria-describedby`) e toque mobile (`>= 44×44px`), codificação acessível (cor + ícone `lucide-react` + rótulo em *sentence case*) e tratamento seguro de `Padrão Gráfico = Nenhum` (`—` sem tooltip quebrado nem probabilidade artificial)
- [ ] T031 [US1] Implementar `TaAnalysesTable` em `frontend/src/features/technical-analysis/components/TaAnalysesTable.tsx` com TanStack Table `8.21.3` (`key={row.id}`, `skeleton-reveal` com altura fixa `CLS < 0.05`, wrapper `overflow-x-auto` com 1ª coluna fixa no mobile) exibindo exatamente as 6 colunas padronizadas (`Ativo/Ticker`, `Sentimento` com `TaTooltipBadge`, `Padrão Gráfico` com probabilidade percentual em `JetBrains Mono tabular-nums` ou `Nenhum`, `Estágio do Padrão` com `TaTooltipBadge` ou `—`, `Data da Análise` e botão `Ver análise`)
- [ ] T032 [US1] Implementar `TechnicalAnalysisPage` em `frontend/src/features/technical-analysis/components/TechnicalAnalysisPage.tsx` (e registrar rota lazy `/technical-analysis` no roteador principal) com abas isoladas `Cripto` e `Ações Americanas (Stocks)` via `tabs-sliding`, cabeçalho do lote ativo com `SpotlightCard-TS-TW` + `StatusMark-TS-TW` (`StaleDataBadge`/`MarketSessionBadge` destacando `Data da Análise` e `statusNotice` pré-07:00 ou dia sem pregão EUA), `TaAnalysesTable` e `NonAdvisoryNotice` segundo `DESIGN.md` (zero violeta, piso `>= 13px`)
- [ ] T033 [P] [US1] Escrever testes de integração Testcontainers PostgreSQL 18 + Flyway `V060`–`V063` em `backend/src/test/java/com/cryptostocks/technicalanalysis/integration/DailyBatchAtomicityIntegrationTest.java` e testes de serviço em `backend/src/test/java/com/cryptostocks/technicalanalysis/application/DailyBatchGenerationServiceTest.java`, validando troca atômica `PROCESSING → PUBLISHED → SUPERSEDED`, leitura pré-07:00 sem tela vazia nem mistura de datas, preservação de `US_STOCKS` em fim de semana/feriado EUA (`NON_TRADING_DAY_PRESERVED`) enquanto `CRYPTO` publica normalmente, e constraints `chk_ta_pattern_consistency`/`UNIQUE(id, market)`
- [ ] T034 [P] [US1] Escrever testes frontend Vitest + Testing Library em `frontend/src/features/technical-analysis/__tests__/TechnicalAnalysisPage.test.tsx`, cobrindo alternância isolada entre `Cripto` e `Ações Americanas (Stocks)`, exatamente 6 colunas visíveis, tooltips acessíveis por hover/teclado/toque em `Sentimento` e `Estágio do Padrão`, linhas com `Padrão Gráfico = Nenhum` sem probabilidade artificial e exibição de `Data da Análise` + `NonAdvisoryNotice`

**Checkpoint**: User Story 1 (MVP) completamente implementada, validada e demonstrável de forma independente.

---

## Phase 4: User Story 2 - Filtragem Multicoluna Combinável em Lógica E (AND) e Busca Rápida de Ativos (Priority: P2)

**Goal**: Disponibilizar filtragem combinável em lógica `E (AND)` entre `Sentimento`, `Padrão Gráfico`, seleção múltipla `OU (OR)` em `Estágio do Padrão` e busca parcial case-insensitive por ativo/ticker, com ordenação por allowlist, paginação, limpeza em 1 clique (`Limpar filtros`), estado vazio orientativo e preservação independente do estado de filtros por aba durante a sessão.

**Independent Test**: Combinar `Sentimento = Bullish` + `Padrão Gráfico = Canal de Alta` + múltiplos estágios (`Emergente`, `Rompimento`, `Reteste`) + busca parcial (`"nv"`/`"NVDA"`), forçar interseção sem resultados verificando estado vazio e restauração completa em 1 clique via `Limpar filtros`, alternar entre `Cripto` e `Ações Americanas (Stocks)` comprovando isolamento por aba e confirmar resposta backend `< 250 ms` (`SC-003 <= 2 s`).

### Implementation & Tests for User Story 2

- [ ] T035 [P] [US2] Definir porta de entrada `QueryAnalysesUseCase` em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/QueryAnalysesUseCase.java`, enum allowlist `AnalysisSortField` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/AnalysisSortField.java` e DTOs `AnalysesFilterRequest`, `AppliedFiltersDto` e `AnalysesPageResponse` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/dto/` (`@Valid`, regex `^[\p{L}\p{N} ._\-/&]+$` em `query` 1..60, `stages` até 4 únicos, `page >= 0`, `size` 1..250 conforme `specs/006-analise-tecnica-auto/contracts/openapi.yaml`)
- [ ] T036 [US2] Implementar consulta parametrizada de filtragem combinada (Criteria/JPQL com escape de `%`/`_`/`\` e `ORDER BY` exclusivo via `AnalysisSortField`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/persistence/TaPersistenceAdapter.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/out/persistence/TaAssetAnalysisSpringRepository.java`, aplicando lógica `AND` entre colunas distintas e `OR` em `pattern_stage IN (:stages)` sobre o lote `PUBLISHED` (`specs/006-analise-tecnica-auto/data-model.md`: `ta_asset_analysis.market`, `ta_asset_analysis.sentiment`, `ta_asset_analysis.pattern_code`, `ta_asset_analysis.pattern_stage`, `ta_asset_analysis.ticker`, `ta_asset_analysis.asset_name`, `ta_asset_analysis.universe_rank`, `ta_asset_analysis.pattern_probability`)
- [ ] T037 [US2] Integrar sanitização de `query` via `TextSanitizerPort#toStrictPlainText`, contagem `totalElements`/`totalInBatch`, facetas `availablePatterns` e retorno coerente `200 OK` (`items: []`, `totalElements: 0`) em combinações sem correspondência (inclusive `pattern=NENHUM` + `stages` preenchido) em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/service/TechnicalAnalysisQueryService.java` e expor os parâmetros completos de `GET /api/v1/technical-analysis/analyses` em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/TechnicalAnalysisController.java`
- [ ] T038 [P] [US2] Implementar store de estado de filtros por aba `useTaFilterStore` em `frontend/src/features/technical-analysis/state/useTaFilterStore.ts` persistindo `Record<'CRYPTO' | 'US_STOCKS', TaFilterState>` em `sessionStorage` com isolamento total entre `Cripto` e `Ações Americanas (Stocks)`, ações para cada coluna, multi-seleção de `Estágio do Padrão`, busca, `sort`/`page`/`size` e `clearFilters` em 1 clique
- [ ] T039 [US2] Implementar `TaFilterBar` em `frontend/src/features/technical-analysis/components/TaFilterBar.tsx` seguindo `DESIGN.md` com seletores `menu-dropdown` via React Portal (nunca cortados por `overflow`), multi-seleção `checkbox-check` para `Estágio do Padrão`, campo de busca com debounce `200ms` e `input-clear-dissolve`, chips de filtros ativos em `flex-wrap`, contador `Counter-TS-TW` (`totalElements` de `totalInBatch`) e botão direto `Limpar filtros` (alvos de toque `>= 44×44px` no mobile)
- [ ] T040 [US2] Integrar `TaFilterBar`, `useTaFilterStore`, cabeçalhos ordenáveis com `icon-swap`, controles de paginação e estado vazio orientativo com botão direto `Limpar filtros` em `frontend/src/features/technical-analysis/components/TaAnalysesTable.tsx` e `frontend/src/features/technical-analysis/components/TechnicalAnalysisPage.tsx`, garantindo cancelamento de requisições concorrentes via `AbortSignal`
- [ ] T041 [P] [US2] Escrever testes de integração Testcontainers PostgreSQL 18 em `backend/src/test/java/com/cryptostocks/technicalanalysis/integration/TechnicalAnalysisFilteringIntegrationTest.java`, validando lógica `AND` entre `sentiment`/`pattern`/`stages`/`query`, lógica `OR` em múltiplos `stages`, busca parcial case-insensitive com metacaracteres `%`/`_`, `pattern=NENHUM` + `stages` retornando `items: []`, ordenação `AnalysisSortField` e latência `p95 < 250 ms` (`SC-003`)
- [ ] T042 [P] [US2] Escrever testes frontend Vitest + Testing Library em `frontend/src/features/technical-analysis/__tests__/TaFilterBarAndTable.test.tsx`, validando filtro único, combinação 3 colunas `AND` + multi-estágio `OR` + busca, estado vazio + `Limpar filtros` em 1 clique e preservação independente de filtros ao alternar entre `Cripto` e `Ações Americanas (Stocks)`

**Checkpoint**: User Stories 1 e 2 funcionando e testáveis de forma independente.

---

## Phase 5: User Story 3 - Visualização Detalhada (`Ver análise`), Gráfico Anotado em Tela Cheia e Postura Não-Consultiva (Priority: P3)

**Goal**: Entregar a visualização detalhada `Ver análise` em dois painéis (gráfico anotado Lightweight Charts `5.3.0` desacoplado à esquerda com suportes/resistências, geometria do padrão, expansão em tela cheia em 1 clique e saída em camadas via tecla `ESC` preservando `Ver análise` e os filtros da tabela; comentário técnico sob demanda em PT-BR com cache diário no lote + fallback determinístico + selo Krypton Ice Cyan, painel `Regiões Importantes` e aviso permanente não-consultivo à direita), com resiliência isolada em caso de falha de `/chart`.

**Independent Test**: Com filtros ativos na tabela, abrir `Ver análise` para um ativo com padrão detectado e para um ativo com `Padrão Gráfico = Nenhum`, confirmar gráfico anotado à esquerda (sem geometria inexistente em `Nenhum`), expandir tela cheia em 1 clique e pressionar `ESC` validando que apenas a tela cheia fecha e que ao fechar `Ver análise` os filtros da tabela permanecem intactos; validar cache hit na 2ª chamada de comentário, fallback determinístico em indisponibilidade de IA, aviso não-consultivo permanente e falha `503` em `/chart` preservando comentário e `Regiões Importantes`.

### Implementation & Tests for User Story 3

- [ ] T043 [P] [US3] Definir portas de entrada `GetAnalysisDetailUseCase`, `GetAnalysisChartUseCase` e `GenerateOrGetCommentaryUseCase` em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/GetAnalysisDetailUseCase.java`, `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/GetAnalysisChartUseCase.java` e `backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/GenerateOrGetCommentaryUseCase.java`
- [ ] T044 [P] [US3] Criar DTOs `record` de detalhe, gráfico anotado e comentário (`AnalysisDetailResponse`, `KeyRegionDto`, `CommentaryBlockDto`, `CommentaryResponse`, `AnalysisChartResponse`, `OhlcvCandleDto`, `TimeValuePointDto`, `ChartGeometryEnvelopeDto`, `PatternGeometryDto`, `GeometryLineDto`, `GeometryPivotDto`, `ChartMarkerDto`) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/dto/` alinhados a `specs/006-analise-tecnica-auto/contracts/openapi.yaml` (todos valores numéricos em `DecimalString` e `nonAdvisoryDisclaimer` obrigatório)
- [ ] T045 [US3] Implementar `getAnalysisDetail` (`includeChart=false` padrão, `@Cacheable("ta-analysis-detail")`) e `getAnalysisChart` desacoplado (`@Cacheable("ta-analysis-chart")`, reutilizando OHLCV diário via `MarketOhlcvProviderPort`, calculando séries `sma20Series`/`sma50Series` em `BigDecimal` e retornando `503 UPSTREAM_UNAVAILABLE` sem impactar o detalhe em caso de indisponibilidade gráfica) em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/service/TechnicalAnalysisQueryService.java` (`specs/006-analise-tecnica-auto/data-model.md`: `ta_asset_analysis.chart_geometry`, `ta_key_region.region_type`, `ta_key_region.price_level`, `ta_key_region.label`, `ta_key_region.contextual_role`, `ta_key_region.touch_count`, `ta_key_region.display_order`)
- [ ] T046 [US3] Implementar `TechnicalCommentaryService` em `backend/src/main/java/com/cryptostocks/technicalanalysis/application/service/TechnicalCommentaryService.java` executando verificação de cache em leitura curta + deduplicação por `analysisId`, invocação de `TechnicalCommentaryAiPort` **fora de `@Transactional`** (correlacionado por `OwnerContextPort` e protegido por Bucket4j AI Tier exclusivamente em cache-miss), sanitização via `TextSanitizerPort` (`toStrictPlainText`, `enforceNonAdvisoryTone`) + `NonAdvisoryGuardrail`, fallback automático para `DeterministicCommentaryGenerator` em falha/cota/timeout/violação, gravação em transação curta (`@Version`, `specs/006-analise-tecnica-auto/data-model.md`: `ta_asset_analysis.commentary_text`, `ta_asset_analysis.commentary_source`, `ta_asset_analysis.commentary_generated_at`, `ta_asset_analysis.version`) e evict pontual de `ta-analysis-detail`
- [ ] T047 [US3] Expor endpoints `GET /api/v1/technical-analysis/analyses/{analysisId}`, `GET /api/v1/technical-analysis/analyses/{analysisId}/chart` e `POST /api/v1/technical-analysis/analyses/{analysisId}/commentary` (com Bucket4j `429` + `Retry-After` + `ProblemDetail` RFC 9457) em `backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/TechnicalAnalysisController.java`
- [ ] T048 [P] [US3] Adicionar chamadas REST (`fetchAnalysisDetail`, `fetchAnalysisChart`, `postGenerateOrGetCommentary`) e hooks TanStack Query desacoplados (`useAnalysisDetailQuery`, `useAnalysisChartQuery` isolada com refetch manual e `useGenerateCommentaryMutation`) em `frontend/src/features/technical-analysis/api/technicalAnalysisApi.ts` e `frontend/src/features/technical-analysis/api/technicalAnalysisQueries.ts`
- [ ] T049 [P] [US3] Implementar o primitivo Canvas 2D `PatternGeometryPrimitive` (`ISeriesPrimitive` do Lightweight Charts `5.3.0`) em `frontend/src/features/technical-analysis/components/PatternGeometryPrimitive.ts` desenhando linhas de canal/tendência, *neckline*, pivôs e preenchimento translúcido sincronizados com `timeToCoordinate`/`priceToCoordinate` (omitido quando `patternCode === 'NENHUM'`)
- [ ] T050 [US3] Implementar `AnnotatedTechnicalChart` em `frontend/src/features/technical-analysis/components/AnnotatedTechnicalChart.tsx` usando estritamente a API v5 de TradingView Lightweight Charts `5.3.0` (`chart.addSeries(CandlestickSeries, ...)`, `chart.addSeries(LineSeries, ...)` para `SMA 20`/`SMA 50`, `candlestickSeries.createPriceLine(...)` para suportes/resistências com prefixo `SUP`/`RES` e tokens `--sem-up`/`--sem-down`, `createSeriesMarkers(...)` para `BREAKOUT`/`RETEST`, `PatternGeometryPrimitive`, `ResizeObserver`, controles de teclado `+`/`-`/`Reset` e resumo textual acessível `sr-only`)
- [ ] T051 [P] [US3] Implementar `FullscreenChartOverlay` em `frontend/src/features/technical-analysis/components/FullscreenChartOverlay.tsx` como portal `fixed inset-0 z-50` reutilizando `AnnotatedTechnicalChart` com todas as anotações preservadas, controle explícito `Minimize2` (`lucide-react`, `icon-swap`) e listener `keydown` em fase de captura (`{ capture: true }`) que intercepta `Escape` (`preventDefault()` + `stopImmediatePropagation()`) fechando exclusivamente a tela cheia e restaurando o foco em `Ver análise`
- [ ] T052 [P] [US3] Implementar `KeyRegionsPanel` em `frontend/src/features/technical-analysis/components/KeyRegionsPanel.tsx` e `TechnicalCommentaryCard` em `frontend/src/features/technical-analysis/components/TechnicalCommentaryCard.tsx`: `KeyRegionsPanel` listando preços exatos em `USD` (`JetBrains Mono tabular-nums`, `formatUsdPrice`, cor + rótulo `Suporte`/`Resistência` e `contextualRole`); `TechnicalCommentaryCard` disparando `POST .../commentary` quando `PENDING`, renderizando superfície neutra `--bg-surface` + borda `1px` + selo **Krypton Ice Cyan (`--accent-info` `#38BDF8` dark / `#0369A1` light, zero violeta)** com `DecryptedText-TS-TW` (`Leitura IA` / `Resumo determinístico`), estados `thinking-states` e `streaming-text` (`frontend/src/shared/motion/`), `QuotaRetryBanner` em `429` e zero `dangerouslySetInnerHTML`
- [ ] T053 [US3] Implementar `AnalysisDetailModal` em `frontend/src/features/technical-analysis/components/AnalysisDetailModal.tsx` (lazy-loading de `AnnotatedTechnicalChart`, layout responsivo 2 painéis com `panel-reveal`/`modal`, `React ErrorBoundary` + estado de falha amigável com botão `Tentar novamente` isolado ao painel esquerdo em erro de `/chart`, painel direito intacto com `TechnicalCommentaryCard`, `KeyRegionsPanel`, metadados e `NonAdvisoryNotice` permanente) e integrar abertura/fechamento em `frontend/src/features/technical-analysis/components/TechnicalAnalysisPage.tsx` preservando os filtros ativos da tabela
- [ ] T054 [P] [US3] Escrever testes backend de comentário sob demanda, cache, fallback determinístico e Bucket4j em `backend/src/test/java/com/cryptostocks/technicalanalysis/application/TechnicalCommentaryServiceTest.java` e `backend/src/test/java/com/cryptostocks/technicalanalysis/integration/TechnicalAnalysisCommentaryIntegrationTest.java`, comprovando invocação de IA fora de `@Transactional`, cache hit `< 50 ms` na 2ª chamada, degradação automática `DETERMINISTIC_FALLBACK` em 429/timeout/violação não-consultiva e conformidade com `chk_ta_commentary_consistency`
- [ ] T055 [P] [US3] Escrever testes frontend Vitest + Testing Library em `frontend/src/features/technical-analysis/__tests__/AnalysisDetailAndFullscreen.test.tsx`, validando layout em 2 painéis, ativo `Padrão Gráfico = Nenhum` sem geometria artificial, expansão em tela cheia em 1 clique + tecla `ESC` em camadas (fechando só a tela cheia e preservando filtros ao retornar à tabela), selo Ice Cyan (`#38BDF8`/`#0369A1`, zero violeta), `NonAdvisoryNotice` permanente e falha simulada `503` em `/chart` preservando painel direito com botão `Tentar novamente`

**Checkpoint**: Todas as User Stories (`US1`, `US2`, `US3`) completas, integradas e validadas de forma independente.

---

## Phase 6: Polish, Hardening de Segurança, Conformidade Arquitetural & Verificação Final

**Purpose**: Fechar os portões constitucionais (`G1`–`G8`), endurecer segurança OWASP ASVS L2, validar fronteiras Spring Modulith/ArchUnit, auditar acabamento visual contra `DESIGN.md` e executar a pirâmide completa de testes e supply chain descrita em `specs/006-analise-tecnica-auto/quickstart.md`.

- [ ] T056 [P] Implementar testes de contrato REST e segurança OWASP ASVS L2 (`MockMvc` + Spring Security Test) em `backend/src/test/java/com/cryptostocks/technicalanalysis/adapter/in/web/TechnicalAnalysisControllerSecurityContractTest.java`, verificando cabeçalhos (`Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`), rejeição `@Valid` contra XSS/SQLi em `query` (`422` RFC 9457 sem stack trace), allowlist `AnalysisSortField` (`400`), `404` em `analysisId` inexistente, `503` isolado em `/chart` e Bucket4j `429` + `Retry-After` na 4ª requisição cache-miss de `POST .../commentary`
- [ ] T057 [P] Implementar testes arquiteturais Spring Modulith (`ApplicationModules.verify()`) e `ArchUnit 1.5.1` em `backend/src/test/java/com/cryptostocks/technicalanalysis/TechnicalAnalysisArchitectureTest.java`, validando `@ApplicationModule(allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`, `@NamedInterface("api")`, zero ciclos, pureza absoluta de `..technicalanalysis.domain..` (zero `org.ta4j`/Spring/JPA/HTTP/Jackson), ausência absoluta de `double`/`Double`/`float`/`Float` em `domain`/`api`/`adapter.in.web`, zero `@Entity` em controllers e proibição de `RestClient`/`HttpClient`/`WebClient` diretos em `006`
- [ ] T058 [P] Executar auditoria visual e polimento de acabamento (`impeccable` + `DESIGN.md`) em `frontend/src/features/technical-analysis/components/`, validando contraste WCAG 2.1 AA em Dark Mode (`#090C12`/`#10151F`/`#161E2B`) e Light Mode (`[data-theme="light"]`), 7 estados interativos completos, `@media (prefers-reduced-motion: reduce)`, responsividade Desktop/Mobile sem rolagem horizontal, ausência de violeta (`OKLCH 270°–330°`), ausência de emojis como ícones e ausência de `dangerouslySetInnerHTML`/GSAP/Hugeicons
- [ ] T059 Executar validação completa ponta a ponta da pirâmide de testes, build e supply chain conforme `specs/006-analise-tecnica-auto/quickstart.md` sobre `backend/pom.xml` (`mvnw test` unitários + Testcontainers PG18 + MockMvc + `TechnicalAnalysisArchitectureTest` + `mvnw verify -Powasp-check cyclonedx:makeAggregateBom`) e `frontend/package.json` (`npx tsc --noEmit`, `npx vitest run src/features/technical-analysis`, `npm run build`, `npm audit --audit-level=high`), validando os Cenários A–E sem regressões

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup — `T001`–`T005`)**: Sem dependências internas ao módulo (requer apenas contratos upstream `shared`, `radar :: api` e `stocks :: api` disponíveis no monólito).
- **Phase 2 (Foundational — `T006`–`T022`)**: Depende de `Phase 1` (`T001`–`T005`) — **BLOQUEIA** o início de todas as User Stories. Dentro de `Phase 2`, `V060` → `V061` → `V062` → `V063` executam em ordem numérica, enquanto API pública (`T010`), domínio (`T011`–`T016`), portas (`T018`), persistência (`T019`), adaptadores Modulith/AI (`T020`–`T021`) e unitários (`T022`) podem rodar em paralelo respeitando dependências de tipos.
- **Phase 3 (US1 P1 MVP — `T023`–`T034`)**: Depende de `Phase 2`. Sem dependência de `US2` ou `US3`.
- **Phase 4 (US2 P2 — `T035`–`T042`)**: Depende de `Phase 2` e integra-se sobre a listagem base de `US1` (`TechnicalAnalysisQueryService`, `TechnicalAnalysisController`, `TaAnalysesTable`, `TechnicalAnalysisPage`), mantendo testabilidade independente.
- **Phase 5 (US3 P3 — `T043`–`T055`)**: Depende de `Phase 2` e integra o acionamento do botão `Ver análise` sobre `TechnicalAnalysisPage` (`US1`/`US2`), preservando filtros de `US2` ao retornar.
- **Phase 6 (Polish & Verification — `T056`–`T059`)**: Depende da conclusão de `US1`, `US2` e `US3`.

### User Story Dependencies

- **User Story 1 (P1 — MVP)**: Inicia imediatamente após `Phase 2` — entrega completa de geração atômica 07:00 BRT, abas isoladas, tabela de 6 colunas e tooltips explicativos.
- **User Story 2 (P2)**: Inicia após `Phase 2` (backend `T035`/`T036`/`T041` e store `T038` podem iniciar em paralelo a `US1`; integração UI `T039`–`T040` acopla sobre `US1`).
- **User Story 3 (P3)**: Inicia após `Phase 2` (backend `T043`–`T047`, primitivo gráfico `T049`, `AnnotatedTechnicalChart` `T050`, `FullscreenChartOverlay` `T051`, `KeyRegionsPanel`/`TechnicalCommentaryCard` `T052` podem evoluir em paralelo a `US2`; `T053` acopla `Ver análise` à página principal).

### Within Each User Story

- Portas de entrada e DTOs `record` (`[P]`) antes de serviços e controllers.
- Serviços (`@Transactional(readOnly = true)` em leitura; IA fora de transação) antes dos endpoints REST.
- Cliente API, primitivos/componentes isolados e stores (`[P]`) antes da composição final na página/modal.
- Testes de integração (Testcontainers PG18) e frontend (Vitest + Testing Library) validam cada checkpoint antes de avançar.

### Parallel Opportunities

- **Setup (`Phase 1`)**: `T002`, `T003`, `T004`, `T005` em paralelo após `T001`.
- **Foundational (`Phase 2`)**: `T010`, `T011`, `T012`, `T013`, `T014`, `T015`, `T016`, `T018`, `T019`, `T020`, `T021`, `T022` paralelizados em frentes distintas (API pública, domínio puro `BigDecimal`, persistência JPA, adaptadores Modulith/AI e testes unitários).
- **US1 (`Phase 3`)**: `T023`, `T026`, `T029`, `T030`, `T033`, `T034` paralelizáveis em arquivos independentes.
- **US2 (`Phase 4`)**: `T035`, `T038`, `T041`, `T042` paralelizáveis entre backend e frontend.
- **US3 (`Phase 5`)**: `T043`, `T044`, `T048`, `T049`, `T051`, `T052`, `T054`, `T055` paralelizáveis com alta concorrência (gráfico, tela cheia, painéis laterais e serviços backend em arquivos distintos).
- **Polish (`Phase 6`)**: `T056`, `T057`, `T058` executam simultaneamente antes do gate final `T059`.

---

## Parallel Examples

### Parallel Example: User Story 1 (MVP)

```text
# Frente Backend (contratos + DTOs em paralelo):
- T023 [P] [US1] backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/RunDailyBatchUseCase.java + GetLatestBatchUseCase.java
- T026 [P] [US1] backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/dto/ (LatestBatchesResponse, BatchSummaryDto, PatternFacetDto, AssetAnalysisRowDto)

# Frente Frontend (API + Tooltip acessível em paralelo):
- T029 [P] [US1] frontend/src/features/technical-analysis/api/technicalAnalysisApi.ts + technicalAnalysisQueries.ts
- T030 [P] [US1] frontend/src/features/technical-analysis/components/TaTooltipBadge.tsx

# Frente Testes (após implementação):
- T033 [P] [US1] backend/src/test/java/com/cryptostocks/technicalanalysis/integration/DailyBatchAtomicityIntegrationTest.java
- T034 [P] [US1] frontend/src/features/technical-analysis/__tests__/TechnicalAnalysisPage.test.tsx
```

### Parallel Example: User Story 2

```text
# Contratos Backend + Store Frontend simultâneos:
- T035 [P] [US2] backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/QueryAnalysesUseCase.java + AnalysisSortField.java + dto/
- T038 [P] [US2] frontend/src/features/technical-analysis/state/useTaFilterStore.ts

# Suítes de teste simultâneas:
- T041 [P] [US2] backend/src/test/java/com/cryptostocks/technicalanalysis/integration/TechnicalAnalysisFilteringIntegrationTest.java
- T042 [P] [US2] frontend/src/features/technical-analysis/__tests__/TaFilterBarAndTable.test.tsx
```

### Parallel Example: User Story 3

```text
# Contratos Backend + Componentes Frontend isolados simultâneos:
- T043 [P] [US3] backend/src/main/java/com/cryptostocks/technicalanalysis/application/port/in/ (GetAnalysisDetailUseCase, GetAnalysisChartUseCase, GenerateOrGetCommentaryUseCase)
- T044 [P] [US3] backend/src/main/java/com/cryptostocks/technicalanalysis/adapter/in/web/dto/ (AnalysisDetailResponse, AnalysisChartResponse, CommentaryResponse, ...)
- T048 [P] [US3] frontend/src/features/technical-analysis/api/technicalAnalysisApi.ts + technicalAnalysisQueries.ts
- T049 [P] [US3] frontend/src/features/technical-analysis/components/PatternGeometryPrimitive.ts
- T051 [P] [US3] frontend/src/features/technical-analysis/components/FullscreenChartOverlay.tsx
- T052 [P] [US3] frontend/src/features/technical-analysis/components/KeyRegionsPanel.tsx + TechnicalCommentaryCard.tsx
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir **Phase 1: Setup** (`T001`–`T005`).
2. Concluir **Phase 2: Foundational** (`T006`–`T022`) — migrações `V060`–`V063`, motor determinístico `BigDecimal`, adaptadores Modulith/JPA/AI e unitários verdes.
3. Concluir **Phase 3: User Story 1** (`T023`–`T034`) — lote atômico 07:00 BRT, abas isoladas `Cripto` / `Ações Americanas (Stocks)`, tabela de 6 colunas e tooltips explicativos.
4. **STOP & VALIDATE**: Validar independentemente `US1` (Cenários A e B de `specs/006-analise-tecnica-auto/quickstart.md`).

### Incremental Delivery

1. **Setup + Foundational** (`T001`–`T022`) → Fundação validada com zero `double`/`float` e zero chamadas externas duplicadas.
2. **+ US1 (`T023`–`T034`)** → **MVP entregável** com análises diárias automatizadas e tooltips nos dois mercados.
3. **+ US2 (`T035`–`T042`)** → Descoberta produtiva com filtros combináveis `AND`/`OR`, busca rápida, limpeza em 1 clique e estado independente por aba.
4. **+ US3 (`T043`–`T055`)** → Jornada analítica completa com `Ver análise`, gráfico Lightweight Charts v5.3 anotado em tela cheia (`ESC` em camadas), comentário técnico sob demanda cacheado com fallback determinístico e postura não-consultiva.
5. **+ Polish & Gate G7 (`T056`–`T059`)** → Segurança OWASP ASVS L2, verificação Spring Modulith + ArchUnit, auditoria visual `DESIGN.md` e verificação de CVEs/SBOM.

### Parallel Team Strategy

- **Após conclusão conjunta de `Phase 1` + `Phase 2`**:
  - **Desenvolvedor A (Backend Batch & Query)**: `US1` (`T023`–`T028`, `T033`) → `US2` (`T035`–`T037`, `T041`) → `T056`/`T057`.
  - **Desenvolvedor B (Backend Detail, Chart & AI Commentary)**: `US3` backend (`T043`–`T047`, `T054`) em paralelo à finalização de `US1`/`US2`.
  - **Desenvolvedor C (Frontend Tabela, Filtros & Design System)**: `US1` UI (`T029`–`T032`, `T034`) → `US2` UI (`T038`–`T040`, `T042`).
  - **Desenvolvedor D (Frontend Gráfico v5.3, Tela Cheia & Detalhe)**: `US3` UI (`T048`–`T053`, `T055`) → polimento `T058`.

---

## Notes

- Todas as referências de campos restritos estão ancoradas explicitamente em `specs/006-analise-tecnica-auto/data-model.md` (`ta_daily_batch.*`, `ta_asset_analysis.*`, `ta_key_region.*` e entidades `DailyBatch.*`, `AssetAnalysis.*`, `KeyRegion.*`).
- O bloco Flyway `V060`–`V069` utiliza `V060`–`V063` (6 slots livres); evoluções futuras além de `V069` devem usar exclusivamente sub-versões `V069_1__...`, `V069_2__...` sem invadir faixas de outros módulos.
- Proibição absoluta de `double`/`float`/`REAL`/`DOUBLE PRECISION`, violeta (`OKLCH 270°–330°`), `dangerouslySetInnerHTML`, emojis como ícone, GSAP/Hugeicons e recomendações imperativas de compra/venda em todo o módulo.
