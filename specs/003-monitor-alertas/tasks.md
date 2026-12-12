# Tasks: Radar Monitor e Alertas Personalizados

**Input**: Documentos de design em `/specs/003-monitor-alertas/`  
**Prerequisites**: `plan.md` (obrigatório), `spec.md` (obrigatório), `research.md`, `data-model.md`, `contracts/openapi.yaml`, `contracts/modulith-api.md`, `quickstart.md`, `DESIGN.md` e `.specify/memory/constitution.md`

**Tests**: Incluídos obrigatoriamente em toda a pirâmide do **Gate G7** da Constituição (unitários puros de domínio `BigDecimal`, integração real Testcontainers PG18/TimescaleDB + Flyway + RLS + Spring Modulith Outbox, contrato REST/segurança MockMvc + OWASP + Bucket4j + `Idempotency-Key`, arquiteturais `ApplicationModules.verify()` + ArchUnit e frontend `tsc --noEmit` + Vitest + Testing Library).

**Organization**: Tarefas agrupadas por User Story em ordem de prioridade (`US1` [P1] → `US2` [P1] → `US3` [P2] → `US4` [P3]) para entrega incremental e validação independente de cada história.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode executar em paralelo (arquivos distintos, sem dependência de tarefa incompleta)
- **[Story]**: História de usuário correspondente (`[US1]`, `[US2]`, `[US3]`, `[US4]`) — usado exclusivamente nas fases de User Story
- Toda tarefa inclui caminho(s) exato(s) de arquivo conforme `specs/003-monitor-alertas/plan.md`

## Path Conventions

- **Backend (Spring Modulith / Java 25 LTS)**: `backend/src/main/java/com/cryptostocks/monitor/`, `backend/src/main/resources/db/migration/`, `backend/src/test/java/com/cryptostocks/monitor/`
- **Frontend (React 19.3.1 / TypeScript 7.0.2 `strict` / Vite 8.4.0)**: `frontend/src/features/monitor/`, `frontend/src/shared/`

---

## Phase 1: Setup (Infraestrutura Compartilhada e Fronteiras do Módulo `monitor`)

**Purpose**: Preparar a estrutura hexagonal fechada do módulo `com.cryptostocks.monitor` (validando os pré-requisitos upstream `007 shared` e `002 radar :: api`), configuração de cache/rate-limit, contratos tipados de cliente e ativos de movimento/UI de `DESIGN.md`.

- [ ] T001 Validar pré-requisitos upstream de `007` (`shared`: `OwnerContextPort`, `TextSanitizerPort`, `CurrencyPreferencePort`, `Clock` UTC) e `002` (`radar :: api`: `RadarCycleCompletedEvent`, `RadarSnapshotQueryPort`, zero chamadas HTTP externas próprias) e criar a árvore de diretórios hexagonal em `backend/src/main/java/com/cryptostocks/monitor/` (sem `adapter/out/marketdata`) e `frontend/src/features/monitor/`
- [ ] T002 [P] Declarar módulo Spring Modulith fechado `@ApplicationModule(displayName = "Monitor & Alerts", allowedDependencies = {"shared", "radar :: api"})` em `backend/src/main/java/com/cryptostocks/monitor/package-info.java` e interface pública `@NamedInterface("api")` em `backend/src/main/java/com/cryptostocks/monitor/api/package-info.java` conforme `specs/003-monitor-alertas/contracts/modulith-api.md`
- [ ] T003 [P] Configurar namespace de cache Caffeine `monitor:preset-details` (TTL 30m, pronto para Redis), limites Bucket4j (`120 req/min` leitura, `30 req/min` burst `10` escrita) e parâmetros de avaliação do módulo `monitor` em `backend/src/main/resources/application.yml`
- [ ] T004 [P] Criar tipos TypeScript `strict: true` (zero `any`) sincronizados com `specs/003-monitor-alertas/contracts/openapi.yaml` em `frontend/src/features/monitor/api/monitorTypes.ts` e cliente REST tipado com suporte a `If-None-Match`/`ETag`, `Idempotency-Key` UUID v4 e parser RFC 9457 `ProblemDetail` em `frontend/src/features/monitor/api/monitorApi.ts`
- [ ] T005 [P] Instalar receitas `transitions.dev` Free Tier requeridas pelo Monitor (`tabs-sliding`, `menu-dropdown`, `modal`, `panel-reveal`, `skeleton-reveal`, `toggle`, `checkbox-check`, `error-state-shake`, `success-check`, `tooltip`, `toast`, `banner-stacking`) em `frontend/src/shared/motion/` e componentes copy-owned `reactbits.dev` (`AnimatedList-TS-TW` com ícones convertidos para `lucide-react`, `StatusMark-TS-TW`, `Counter-TS-TW`, `ClickSpark-TS-TW`) em `frontend/src/shared/components/reactbits/` via registry `@react-bits` de `frontend/components.json` conforme `DESIGN.md`

---

## Phase 2: Foundational (Pré-requisitos Bloqueantes — Flyway `V030`–`V035`, Domínio Puro `BigDecimal` e Arquitetura)

**Purpose**: Construir a fundação de persistência (`mn_*`, hipertabela TimescaleDB, `FORCE ROW LEVEL SECURITY`, idempotência), o motor determinístico de avaliação `AND` + detector de contradições em Java puro (`BigDecimal` exclusivo), adaptadores base e testes arquiteturais/unitários de domínio.

**⚠️ CRITICAL**: Nenhuma User Story (`Phase 3`–`Phase 6`) pode iniciar antes da conclusão desta fase.

- [ ] T006 Criar migração `backend/src/main/resources/db/migration/V030__monitor_schema_core.sql` criando `mn_preset_filter` e `mn_custom_alert` com índices B-Tree + GIN e restrições canônicas de `specs/003-monitor-alertas/data-model.md` (`mn_preset_filter.id`, `mn_preset_filter.slug`, `mn_preset_filter.name`, `mn_preset_filter.operational_profile`, `mn_preset_filter.icon`, `mn_preset_filter.color`, `mn_preset_filter.short_summary`, `mn_preset_filter.description`, `mn_preset_filter.risk_notes`, `mn_preset_filter.conditions_json`, `mn_preset_filter.display_order`, `mn_preset_filter.active`, `mn_preset_filter.created_at`, `mn_preset_filter.updated_at`; `mn_custom_alert.id`, `mn_custom_alert.owner_id`, `mn_custom_alert.name`, `mn_custom_alert.icon`, `mn_custom_alert.color`, `mn_custom_alert.description`, `mn_custom_alert.conditions_json`, `mn_custom_alert.version`, `mn_custom_alert.created_at`, `mn_custom_alert.updated_at`)
- [ ] T007 Criar migração `backend/src/main/resources/db/migration/V031__monitor_seed_presets.sql` inserindo de forma idempotente (`ON CONFLICT (slug) DO NOTHING`) os 13 presets curados (`Day Trade 1h`, `Swing Trade 4h`, `Position Trade Diário/Semanal`) em `mn_preset_filter` com descrições, `risk_notes` estritamente informativos e regras JSONB conforme `specs/003-monitor-alertas/data-model.md` (`PresetFilter.id`, `PresetFilter.slug`, `PresetFilter.operationalProfile`, `PresetFilter.conditionsJson`, `PresetFilter.riskNotes`, `PresetFilter.displayOrder`)
- [ ] T008 Criar migração `backend/src/main/resources/db/migration/V032__monitor_alert_event_hypertable.sql` criando a hipertabela TimescaleDB `mn_alert_event` (`chunk_time_interval = 7 dias`, compressão após 7 dias, política de retenção 30 dias), PK `(triggered_at, id)`, índices e constraints de `specs/003-monitor-alertas/data-model.md` (`mn_alert_event.id`, `mn_alert_event.triggered_at`, `mn_alert_event.cycle_id`, `mn_alert_event.filter_origin`, `mn_alert_event.filter_id`, `mn_alert_event.owner_id`, `mn_alert_event.asset_symbol`, `mn_alert_event.asset_name`, `mn_alert_event.market_cap_rank`, `mn_alert_event.is_stablecoin`, `mn_alert_event.trigger_price_usd`, `mn_alert_event.filter_name_snapshot`, `mn_alert_event.filter_icon_snapshot`, `mn_alert_event.filter_color_snapshot`, `mn_alert_event.matched_metrics_json`)
- [ ] T009 Criar migração `backend/src/main/resources/db/migration/V033__monitor_active_state_and_cycle_log.sql` criando `mn_active_alert_state` (com coluna gerada `filter_id`, FKs `ON DELETE CASCADE` internas ao módulo e constraints de unicidade/origem) e `mn_evaluation_cycle_checkpoint` conforme `specs/003-monitor-alertas/data-model.md` (`mn_active_alert_state.id`, `mn_active_alert_state.filter_origin`, `mn_active_alert_state.preset_filter_id`, `mn_active_alert_state.custom_alert_id`, `mn_active_alert_state.filter_id`, `mn_active_alert_state.owner_id`, `mn_active_alert_state.asset_symbol`, `mn_active_alert_state.asset_name`, `mn_active_alert_state.market_cap_rank`, `mn_active_alert_state.is_stablecoin`, `mn_active_alert_state.trigger_price_usd`, `mn_active_alert_state.current_price_usd`, `mn_active_alert_state.activated_at`, `mn_active_alert_state.last_verified_at`, `mn_active_alert_state.matched_metrics_json`; `mn_evaluation_cycle_checkpoint.cycle_id`, `mn_evaluation_cycle_checkpoint.radar_evaluated_at`, `mn_evaluation_cycle_checkpoint.processed_at`, `mn_evaluation_cycle_checkpoint.evaluated_asset_count`, `mn_evaluation_cycle_checkpoint.events_emitted_count`, `mn_evaluation_cycle_checkpoint.active_states_count`, `mn_evaluation_cycle_checkpoint.stale`)
- [ ] T010 Criar migração `backend/src/main/resources/db/migration/V034__monitor_preferences_and_idempotency.sql` criando `mn_monitor_preference` e `mn_idempotency_record` (suporte transacional a `Idempotency-Key` em `POST`/`PUT /api/v1/monitor/filters/custom`) conforme `specs/003-monitor-alertas/data-model.md` (`mn_monitor_preference.owner_id`, `mn_monitor_preference.active_mode`, `mn_monitor_preference.selected_filter_ids`, `mn_monitor_preference.sound_alert_enabled`, `mn_monitor_preference.version`, `mn_monitor_preference.updated_at`; `mn_idempotency_record.owner_id`, `mn_idempotency_record.idempotency_key`, `mn_idempotency_record.operation`, `mn_idempotency_record.request_hash`, `mn_idempotency_record.response_status`, `mn_idempotency_record.response_body_json`, `mn_idempotency_record.created_at`, `mn_idempotency_record.expires_at`)
- [ ] T011 Criar migração `backend/src/main/resources/db/migration/V035__monitor_rls_policies.sql` ativando `ENABLE ROW LEVEL SECURITY` e `FORCE ROW LEVEL SECURITY` com políticas `owner_isolation` em `mn_custom_alert`, `mn_monitor_preference`, `mn_idempotency_record`, `mn_alert_event` e `mn_active_alert_state`, aplicando `REVOKE INSERT, UPDATE, DELETE` em `mn_preset_filter` para `app_user`, definindo privilégios mínimos do papel `monitor_evaluator` e executando `GRANT monitor_evaluator TO app_user` para ativação transacional `SET LOCAL ROLE monitor_evaluator` conforme `specs/003-monitor-alertas/data-model.md`
- [ ] T012 [P] Implementar enums e tipos selados puros de domínio `MonitorMode.java`, `FilterOrigin.java`, `OperationalProfile.java`, `AlertIcon.java`, `AlertColor.java` (paleta neutra/emerald/cyan/amber/rose/zinc de `DESIGN.md`: `EMERALD`, `CYAN`, `AMBER`, `ROSE`, `SLATE`, `ZINC` — zero `INDIGO`/`VIOLET`), `IndicatorType.java` e `EvaluationOutcome.java` (`sealed interface` `Matched | NotMatched | InsufficientData`, zero Spring/JPA/Jackson) em `backend/src/main/java/com/cryptostocks/monitor/domain/model/` citando `specs/003-monitor-alertas/data-model.md` (`PresetFilter.operationalProfile`, `PresetFilter.icon`, `PresetFilter.color`, `CustomAlert.icon`, `CustomAlert.color`, `MonitorPreference.activeMode`)
- [ ] T013 [P] Implementar `sealed interface RuleCondition` para os 8 indicadores técnicos (incluindo `TREND_TRANSITION` alinhado com `002` `STABLE_*` + `UNCHANGED` e `MOVING_AVERAGE_CROSS` estritamente em `{ABOVE, BELOW}`) e projeção imutável `AssetSnapshotView` (100% `BigDecimal` e `Instant` UTC) em `backend/src/main/java/com/cryptostocks/monitor/domain/model/RuleCondition.java` e `backend/src/main/java/com/cryptostocks/monitor/domain/model/AssetSnapshotView.java`, aplicando a matriz canônica de `specs/003-monitor-alertas/data-model.md` (`RuleCondition.indicator`, `RuleCondition.timeframe`, `RuleCondition.parameter`, `RuleCondition.operator`, `RuleCondition.thresholdValue`, `RuleCondition.targetStates`)
- [ ] T014 [P] Implementar entidades puras de domínio `PresetFilter.java`, `CustomAlert.java`, `AlertEvent.java`, `ActiveAlertState.java` e `MonitorPreference.java` em `backend/src/main/java/com/cryptostocks/monitor/domain/model/` em estrita aderência a `specs/003-monitor-alertas/data-model.md` (`PresetFilter.conditionsJson`, `CustomAlert.ownerId`, `CustomAlert.name`, `CustomAlert.description`, `CustomAlert.conditionsJson`, `CustomAlert.version`, `AlertEvent.triggerPriceUsd`, `AlertEvent.isStablecoin`, `ActiveAlertState.currentPriceUsd`, `MonitorPreference.selectedFilterIds`, `MonitorPreference.soundAlertEnabled`)
- [ ] T015 [P] Implementar álgebra exata de intervalos decimais (`MathContext(20, HALF_EVEN)`) em `backend/src/main/java/com/cryptostocks/monitor/domain/service/BigDecimalInterval.java` e detector estático de contradições lógicas `AND` + validação estrutural dinâmica em `backend/src/main/java/com/cryptostocks/monitor/domain/service/RuleContradictionDetector.java` cobrindo interseções numéricas, categóricas e mistas de `specs/003-monitor-alertas/data-model.md` (`RuleCondition.indicator`, `RuleCondition.timeframe`, `RuleCondition.parameter`, `RuleCondition.operator`, `RuleCondition.thresholdValue`, `RuleCondition.targetStates`)
- [ ] T016 [P] Implementar avaliador determinístico de regras `AND` em Java puro (`BigDecimal`, preservação integral de `isStablecoin = true`, tratamento `InsufficientData` para valores `null`) em `backend/src/main/java/com/cryptostocks/monitor/domain/service/AlertRuleEvaluator.java` e reconciliador de transições `Real Time` (`BELOW -> ABOVE`, `ABOVE -> BELOW`) vs `Business` em `backend/src/main/java/com/cryptostocks/monitor/domain/service/AlertTransitionReconciler.java`
- [ ] T017 [P] Implementar porta interna `RadarSnapshotReadPort.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/out/RadarSnapshotReadPort.java` e adaptador em processo `RadarSnapshotQueryAdapter.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/radar/RadarSnapshotQueryAdapter.java` delegando exclusivamente para `com.cryptostocks.radar.api.RadarSnapshotQueryPort` (`findAllCurrentSnapshots`, `findCurrentSnapshotBySymbol`, `findInlineChartData`) com zero chamadas HTTP externas
- [ ] T018 [P] Implementar mappers Jackson 3 (`WRITE_BIGDECIMAL_AS_PLAIN`, `FAIL_ON_UNKNOWN_PROPERTIES`) para `RuleCondition` JSONB e `matched_metrics_json` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/mapper/RuleConditionJsonMapper.java` e `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/mapper/MonitorPersistenceMapper.java`
- [ ] T019 [P] Implementar contratos públicos do módulo `MonitorAlertTriggeredEvent.java` e `MonitorSummaryQueryPort.java` em `backend/src/main/java/com/cryptostocks/monitor/api/` conforme `specs/003-monitor-alertas/contracts/modulith-api.md`
- [ ] T020 [P] Implementar entidades JPA de preferências e idempotência `MonitorPreferenceJpaEntity.java` (`@Version` + `owner_id`) e `IdempotencyRecordJpaEntity.java`, portas `MonitorPreferenceRepositoryPort.java` e `IdempotencyRecordRepositoryPort.java`, repositórios Spring Data JPA e adaptadores `MonitorPreferencePersistenceAdapter.java` e `IdempotencyRecordPersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/monitor/` respeitando `specs/003-monitor-alertas/data-model.md` (`mn_monitor_preference.*`, `mn_idempotency_record.*`)
- [ ] T021 [P] Criar testes unitários puros de domínio em `backend/src/test/java/com/cryptostocks/monitor/domain/AlertRuleEvaluatorTest.java`, `backend/src/test/java/com/cryptostocks/monitor/domain/RuleContradictionDetectorTest.java` e `backend/src/test/java/com/cryptostocks/monitor/domain/AlertTransitionReconcilerTest.java` cobrindo precisão `BigDecimal`, os 8 indicadores (`ABOVE`/`BELOW`, `STABLE_*`), contradições numéricas/categóricas/mistas, preservação de stablecoins (`USDT`, `USDC`, `PYUSD`), `InsufficientData` e máquina de estados `Business` vs `Real Time`
- [ ] T022 [P] Criar teste arquitetural em `backend/src/test/java/com/cryptostocks/monitor/MonitorArchitectureTest.java` executando `ApplicationModules.verify()` e regras ArchUnit `1.5.1` (pureza hexagonal de `monitor.domain`, zero clientes HTTP em `monitor`, zero `@Entity` em `adapter.in.web`, zero `@Autowired` em campos e zero ponto flutuante binário em domínio/DTOs)

**Checkpoint**: Fundação concluída (`V030`–`V035`, `MonitorPreference`/`IdempotencyRecord`, domínio puro validado por testes unitários e ArchUnit/Modulith) — implementação das User Stories pode prosseguir.

---

## Phase 3: User Story 1 - Acompanhamento de Alertas nos Modos Real Time e Business com Leitura de Risco e Gráfico Rápido (Priority: P1) 🎯 MVP

**Goal**: Entregar o feed operacional do **Indicadores → Monitor** (sub-aba #1 unificada com `Tela cheia`) nos modos `Real Time` (cronológico dirigido a cada 5 minutos por `RadarCycleCompletedEvent` com horário exato BRT, tempo relativo, destaque visual discreto e alerta sonoro opcional em 1 clique desligado por padrão) e `Business` (estados ativos persistentes com saída automática), preferências persistidas (`GET`/`PUT /api/v1/monitor/preferences`), mantendo stablecoins (`USDT`, `USDC`, `PYUSD`) visíveis como sinal *risk-off*, estado vazio informativo sem erro e abertura de `QuickChartModal` em `USD` preservando modo e filtros.

**Independent Test**: Acessar **Indicadores → Monitor** (sub-aba #1 com suporte a `Tela cheia`), verificar feed `Real Time` ordenado por recência com `Rank`, horário exato e tempo relativo após ciclo `5m`, alternar para `Business` confirmando remoção automática ao encerrar condição, validar exibição normal de `USDT`/`USDC`/`PYUSD`, testar som 1-clique + persistência de preferências, abrir e fechar `QuickChartModal` em `USD` sem perda de estado e verificar o estado vazio informativo quando não houver correspondências.

### Tests for User Story 1 ⚠️

> **NOTE**: Escrever estes testes primeiro e confirmar falha antes da implementação correspondente.

- [ ] T023 [P] [US1] Criar teste de integração real com Testcontainers (`timescale/timescaledb:2.31.2-pg18`, Flyway `V030`–`V035` e `EventPublicationRegistry`) em `backend/src/test/java/com/cryptostocks/monitor/integration/MonitorEventListenerIT.java` validando consumo idempotente de `RadarCycleCompletedEvent`, ativação `SET LOCAL ROLE monitor_evaluator`, checkpoint em `mn_evaluation_cycle_checkpoint`, gravação na hipertabela `mn_alert_event`, reconciliação `INATIVO → ATIVO → ENCERRADO` em `mn_active_alert_state`, propagação de `stale = true` e visibilidade de stablecoins (`USDT`, `USDC`, `PYUSD`)
- [ ] T024 [P] [US1] Criar teste de contrato REST e segurança `MockMvc` em `backend/src/test/java/com/cryptostocks/monitor/web/MonitorFeedAndPreferenceWebTest.java` validando `GET /api/v1/monitor/feed` (`If-None-Match` → `304`, `SortWhitelistResolver` anti-SQLi → `422`), `GET /api/v1/monitor/assets/{symbol}/quick-chart`, `GET`/`PUT /api/v1/monitor/preferences` (`@Version`, `409 OPTIMISTIC_LOCK_CONFLICT`, `400 VALIDATION_ERROR`) e cabeçalhos OWASP
- [ ] T025 [P] [US1] Criar testes Vitest + Testing Library em `frontend/src/features/monitor/__tests__/MonitorFeedList.test.tsx` e `frontend/src/features/monitor/__tests__/useAlertSoundCue.test.ts` cobrindo renderização cronológica `Real Time` (horário local BRT + tempo relativo), listagem `Business`, destaque de novos eventos (`aria-live="polite"`), som desligado por padrão (1 clique Web Audio API), marcador `Stablecoin · Sinal Risk-Off` sem supressão, estado vazio sem erro, alternância `Tela cheia` e abertura de `QuickChartModal` preservando `USD`

### Implementation for User Story 1

- [ ] T026 [P] [US1] Implementar entidades JPA isoladas `AlertEventJpaEntity.java`, `ActiveAlertStateJpaEntity.java` e `EvaluationCycleCheckpointJpaEntity.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/entity/` mapeando as restrições canônicas de `specs/003-monitor-alertas/data-model.md` (`mn_alert_event.*`, `mn_active_alert_state.*`, `mn_evaluation_cycle_checkpoint.*`)
- [ ] T027 [P] [US1] Implementar portas de saída `AlertEventRepositoryPort.java`, `ActiveAlertStateRepositoryPort.java` e `CycleCheckpointRepositoryPort.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/out/` e respectivos repositórios Spring Data JPA + adaptadores `AlertEventPersistenceAdapter.java`, `ActiveAlertStatePersistenceAdapter.java` e `CycleCheckpointPersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/` (aplicando `SET LOCAL ROLE monitor_evaluator` apenas nas gravações de avaliação e `SortWhitelistResolver` allowlist estrita `triggeredAt`, `activatedAt`, `marketCapRank`, `assetSymbol`)
- [ ] T028 [US1] Implementar `EvaluateMonitorCycleUseCase.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/in/EvaluateMonitorCycleUseCase.java` e `EvaluateMonitorCycleService.java` em `backend/src/main/java/com/cryptostocks/monitor/application/service/EvaluateMonitorCycleService.java` (também implementando `MonitorSummaryQueryPort`) avaliando o lote Top 250 via `RadarSnapshotReadPort` (0 chamadas externas), reconciliando presets e alertas customizados por `owner_id` (`OwnerContextPort.runAs`), preservando estados válidos sob `stale = true`, persistindo `mn_evaluation_cycle_checkpoint` com idempotência por `cycleId` e publicando `MonitorAlertTriggeredEvent`
- [ ] T029 [US1] Implementar listener `@ApplicationModuleListener` em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/event/RadarCycleCompletedEventListener.java` consumindo `com.cryptostocks.radar.api.RadarCycleCompletedEvent` e delegando para `EvaluateMonitorCycleUseCase`
- [ ] T030 [P] [US1] Implementar `QueryMonitorFeedUseCase.java`, `GetMonitorQuickChartUseCase.java` e `ManageMonitorPreferenceUseCase.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/in/` junto aos serviços `@Transactional` (`readOnly = true` nas consultas) `MonitorFeedQueryService.java` (união `OR` dos filtros selecionados, preservação de múltiplas ocorrências por ativo, `ETag` por ciclo, `preferredCurrency` via `CurrencyPreferencePort` e `disclaimer` não-consultivo), `MonitorQuickChartService.java` (delegação em processo a `RadarSnapshotReadPort.findInlineChartData` preservando moeda `USD` padrão) e `ManageMonitorPreferenceService.java` (criação lazy `REAL_TIME` + `soundAlertEnabled = false`, validação de até 30 `selectedFilterIds`, `@Version` → `409 OPTIMISTIC_LOCK_CONFLICT`) em `backend/src/main/java/com/cryptostocks/monitor/application/service/`
- [ ] T031 [US1] Implementar DTOs `record` imutáveis `MonitorFeedItemDto.java`, `MonitorFeedResponseDto.java`, `OhlcvPointDto.java`, `QuickChartResponseDto.java`, `MonitorPreferenceUpdateRequestDto.java` e `MonitorPreferenceResponseDto.java` (`DecimalString`, `@Valid`, `additionalProperties: false`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/dto/` e controllers enxutos `MonitorFeedController.java` (`GET /api/v1/monitor/feed` com `If-None-Match` → `304`), `MonitorQuickChartController.java` (`GET /api/v1/monitor/assets/{symbol}/quick-chart`) e `MonitorPreferenceController.java` (`GET`/`PUT /api/v1/monitor/preferences`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/`
- [ ] T032 [P] [US1] Implementar `useMonitorFeed.ts` (TanStack Query com `ETag`/`304`, polling leve de 30s com `refetchIntervalInBackground: false`, detecção de novos eventos com realce visual discreto de 4s e relógio local 15s para tempo relativo + horário BRT via `Intl.DateTimeFormat`), `useMonitorPreferences.ts` (restauração inicial do PostgreSQL sem depender de `localStorage` e sincronização `version`) e `useAlertSoundCue.ts` (Web Audio API `OscillatorNode` + `GainNode` ~220ms, padrão desligado, degradação silenciosa compatível com CSP) em `frontend/src/features/monitor/hooks/`
- [ ] T033 [P] [US1] Implementar/integrar o modal compartilhado `QuickChartModal.tsx` em `frontend/src/shared/components/QuickChartModal.tsx` utilizando TradingView Lightweight Charts `5.3.0` (`addSeries(CandlestickSeries/HistogramSeries/LineSeries)` para Preço, Volume e RSI), seletores `30m`/`1h`/`4h`/`1d`/`1w`, preservação da moeda `USD`, receita `modal` com focus trap/`ESC` e `NonAdvisoryNotice` obrigatório conforme `DESIGN.md`
- [ ] T034 [P] [US1] Implementar `MonitorToolbar.tsx` (alternador `Real Time`/`Business`, `StatusMark-TS-TW` de frescor `FRESH`/`STALE`, controle `toggle` de alerta sonoro em 1 clique com ícone `lucide-react` `Volume2`/`VolumeX`, botão `Tela cheia` do shell unificado e gatilho `+ Visualizar e cadastrar alertas`) e `MonitorEmptyState.tsx` (estado vazio informativo sem erro com atalhos para ajustar filtros ou alternar modo) em `frontend/src/features/monitor/components/`
- [ ] T035 [US1] Implementar `MonitorFeedList.tsx` em `frontend/src/features/monitor/components/MonitorFeedList.tsx` utilizando `AnimatedList-TS-TW` (ícones exclusivamente `lucide-react`, respeitando `prefers-reduced-motion`) para inserções ao vivo no feed `Real Time` e listagem `Business`, exibindo ativo, `Rank` (`JetBrains Mono tabular-nums`), identidade visual do alerta (`EMERALD`/`CYAN`/`AMBER`/`ROSE`/`SLATE`/`ZINC`, zero violeta `OKLCH 270°–330°`), marcador `Stablecoin · Sinal Risk-Off` sem supressão, horário exato BRT + tempo relativo, skeleton `skeleton-reveal` de altura fixa (`CLS < 0.05`) e botão de 1 clique para abrir `QuickChartModal`
- [ ] T036 [US1] Implementar `RadarMonitorPage.tsx` em `frontend/src/features/monitor/pages/RadarMonitorPage.tsx` integrando `Monitor` como sub-aba #1 em `IndicadoresLayout.tsx` (barra horizontal unificada de 13 sub-abas de `Indicadores` com `tabs-sliding` + `Tela cheia`), cabeçalho macro persistente, `MonitorToolbar`, `MonitorFeedList`, `MonitorEmptyState`, `QuickChartModal` (preservando modo e filtros ao fechar) e `NonAdvisoryNotice` visível

**Checkpoint**: User Story 1 (MVP) 100% funcional e testável de forma independente ponta a ponta.

---

## Phase 4: User Story 2 - Seleção Múltipla de Filtros Pré-definidos por Horizonte Operacional e Recuperação Graciosa de Detalhes (Priority: P1)

**Goal**: Disponibilizar o seletor de filtros em duas abas (`Pré-definidos` com os 13 presets curados em `Day Trade 1h`, `Swing Trade 4h` e `Position Trade Diário/Semanal`, e `Customizados`), permitir seleção múltipla com união (`OR`) e limpeza em 1 clique, e isolar o carregamento de detalhes/cuidados de risco em endpoint dedicado com recuperação graciosa (`Tentar novamente`) sem desmarcar filtros nem interromper o feed.

**Independent Test**: Abrir o seletor de filtros, confirmar separação `Pré-definidos` vs `Customizados` e os 13 presets agrupados por perfil operacional, habilitar múltiplos filtros simultaneamente nos modos `Real Time` e `Business` (< 3s sem reload), limpar seleção em 1 clique e simular HTTP `503 FILTER_DETAILS_UNAVAILABLE` exclusivamente em `GET /api/v1/monitor/filters/{bullishSupremoId}/details` para confirmar aviso isolado + recuperação ao clicar em `Tentar novamente`.

### Tests for User Story 2 ⚠️

> **NOTE**: Escrever estes testes primeiro e confirmar falha antes da implementação correspondente.

- [ ] T037 [P] [US2] Criar teste de contrato REST `MockMvc` em `backend/src/test/java/com/cryptostocks/monitor/web/MonitorFilterControllerWebTest.java` validando `GET /api/v1/monitor/filters/presets` (13 presets e filtro `operationalProfile`), `GET /api/v1/monitor/filters/{filterId}/details` (incl. `503 FILTER_DETAILS_UNAVAILABLE` RFC 9457 sem afetar listagem/feed) e `GET /api/v1/monitor/filters/builder-schema`
- [ ] T038 [P] [US2] Criar teste frontend Vitest + Testing Library em `frontend/src/features/monitor/__tests__/FilterDetailsPopover.test.tsx` validando agrupamento dos 13 presets em `Day Trade 1h`, `Swing Trade 4h` e `Position Trade Diário/Semanal`, seleção múltipla + ação `Limpar seleção`, isolamento de falha `503 FILTER_DETAILS_UNAVAILABLE` em `Bullish Supremo` (sem desmarcar o filtro nem travar o feed) e recarregamento bem-sucedido via botão `Tentar novamente`

### Implementation for User Story 2

- [ ] T039 [P] [US2] Implementar entidade JPA somente leitura `PresetFilterJpaEntity.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/entity/PresetFilterJpaEntity.java`, porta `PresetFilterRepositoryPort.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/out/PresetFilterRepositoryPort.java`, repositório `PresetFilterJpaRepository.java` e adaptador `PresetFilterPersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/` respeitando `specs/003-monitor-alertas/data-model.md` (`mn_preset_filter.id`, `mn_preset_filter.slug`, `mn_preset_filter.name`, `mn_preset_filter.operational_profile`, `mn_preset_filter.icon`, `mn_preset_filter.color`, `mn_preset_filter.short_summary`, `mn_preset_filter.description`, `mn_preset_filter.risk_notes`, `mn_preset_filter.conditions_json`, `mn_preset_filter.display_order`, `mn_preset_filter.active`)
- [ ] T040 [US2] Implementar casos de uso `ListAlertFiltersUseCase.java` e `GetFilterDetailsUseCase.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/in/` e serviço `FilterDetailsQueryService.java` (`@Transactional(readOnly = true)`, `@Cacheable("monitor:preset-details")`, contagem `activeAssetCount`, resumo legível de critérios `AND`, `riskNotes` não-consultivas e tradução de indisponibilidade isolada para `503 FILTER_DETAILS_UNAVAILABLE`) em `backend/src/main/java/com/cryptostocks/monitor/application/service/FilterDetailsQueryService.java`
- [ ] T041 [US2] Implementar DTOs `PresetFilterSummaryDto.java`, `PresetFilterListResponseDto.java`, `FilterDetailsResponseDto.java`, `IndicatorSchemaSpecDto.java` e `BuilderSchemaResponseDto.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/dto/` e `MonitorFilterController.java` (`GET /api/v1/monitor/filters/presets` com filtro opcional `operationalProfile`, endpoint isolado `GET /api/v1/monitor/filters/{filterId}/details` e `GET /api/v1/monitor/filters/builder-schema`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/MonitorFilterController.java`
- [ ] T042 [P] [US2] Implementar hook isolado `useFilterDetails.ts` (`queryKey: ['monitor', 'filter-details', filterId]`, `retry: 0` automático + `refetch()` manual) em `frontend/src/features/monitor/hooks/useFilterDetails.ts`
- [ ] T043 [P] [US2] Implementar `FilterDetailsPopover.tsx` em `frontend/src/features/monitor/components/FilterDetailsPopover.tsx` renderizado via Portal (`menu-dropdown`/`panel-reveal`, sem corte em `overflow`), exibindo descrição técnica, lista de critérios `AND`, pontos de atenção de risco e `NonAdvisoryNotice`; em erro `503`, apresenta aviso isolado com botão secundário `Tentar novamente` sem desmarcar o filtro
- [ ] T044 [US2] Implementar `FilterSelectorPanel.tsx` em `frontend/src/features/monitor/components/FilterSelectorPanel.tsx` com duas abas distintas (`Pré-definidos` nos 3 perfis operacionais e `Customizados`), seleção múltipla com `checkbox-check` (`>= 44×44px` no mobile), chips ativos em `flex-wrap` com `Counter-TS-TW` de filtros selecionados, desmarcação individual e ação `Limpar seleção` em 1 clique, integrando-o em `frontend/src/features/monitor/pages/RadarMonitorPage.tsx`

**Checkpoint**: User Stories 1 e 2 funcionais e testáveis de forma independente (catálogo de 13 presets, multi-filtro `OR` e resiliência isolada de detalhes).

---

## Phase 5: User Story 3 - Construtor e Ciclo de Vida Completo de Alertas Customizados com Regras Combinadas em Lógica E (Priority: P2)

**Goal**: Entregar o gerenciador `+ Visualizar e cadastrar alertas` com CRUD completo (criar, visualizar, editar, excluir com confirmação explícita), metadados visuais sanitizados (`Nome`, `Ícone`, `Cor`, `Descrição`), construtor dinâmico para os 8 indicadores em lógica `E (AND)`, bloqueio imediato de contradições lógicas (RFC 9457 `422 LOGICAL_CONTRADICTION`), exibição exclusiva na aba `Customizados` (mesmo sob colisão de nome com presets), proteção transacional `Idempotency-Key` e reavaliação imediata do feed sobre o último snapshot Top 250 sem chamadas externas.

**Independent Test**: Clicar em `+ Visualizar e cadastrar alertas`, alternar indicadores verificando adaptação dinâmica dos campos (ex.: `Capitalização de Mercado` sem `timeframe`), validar bloqueio de regras vazias/incompletas (`400`) e contraditórias (`422` com `error-state-shake`), criar alerta com duas condições `AND`, confirmar exibição exclusiva na aba `Customizados`, editar um alerta ativo confirmando reavaliação imediata do feed e excluir mediante confirmação preservando os demais filtros marcados.

### Tests for User Story 3 ⚠️

> **NOTE**: Escrever estes testes primeiro e confirmar falha antes da implementação correspondente.

- [ ] T045 [P] [US3] Criar teste de contrato REST e segurança OWASP ASVS `CustomAlertControllerSecurityTest.java` em `backend/src/test/java/com/cryptostocks/monitor/web/CustomAlertControllerSecurityTest.java` verificando cabeçalhos HTTP (`Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`), sanitização anti-XSS em `name`/`description`, bloqueio RFC 9457 `400 VALIDATION_ERROR` e `422 LOGICAL_CONTRADICTION` (zero stack trace), rate limiting Bucket4j (`429 RATE_LIMIT_EXCEEDED` + `Retry-After`) e validação do header `Idempotency-Key`
- [ ] T046 [P] [US3] Criar teste frontend Vitest + Testing Library em `frontend/src/features/monitor/__tests__/CustomAlertBuilderForm.test.tsx` validando adaptação dinâmica de campos a partir de `BuilderSchemaResponse`, feedback imediato de contradição lógica RFC 9457 com `ProblemDetailAlert` + `error-state-shake` (`aria-invalid`), preservação de inputs em erro e ciclo criar/editar/excluir com confirmação explícita

### Implementation for User Story 3

- [ ] T047 [P] [US3] Implementar entidade JPA `CustomAlertJpaEntity.java` (com `@Version` e `owner_id`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/entity/CustomAlertJpaEntity.java`, porta `CustomAlertRepositoryPort.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/out/CustomAlertRepositoryPort.java`, repositório `CustomAlertJpaRepository.java` e adaptador `CustomAlertPersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/` aplicando as restrições de `specs/003-monitor-alertas/data-model.md` (`mn_custom_alert.id`, `mn_custom_alert.owner_id`, `mn_custom_alert.name`, `mn_custom_alert.icon`, `mn_custom_alert.color`, `mn_custom_alert.description`, `mn_custom_alert.conditions_json`, `mn_custom_alert.version`, `mn_custom_alert.created_at`, `mn_custom_alert.updated_at`)
- [ ] T048 [US3] Implementar `ManageCustomAlertUseCase.java` em `backend/src/main/java/com/cryptostocks/monitor/application/port/in/ManageCustomAlertUseCase.java` e `ManageCustomAlertService.java` em `backend/src/main/java/com/cryptostocks/monitor/application/service/ManageCustomAlertService.java` aplicando sanitização `TextSanitizerPort.toStrictPlainText` (`name` 3..80, `description` <= 500), quota defensiva de 50 alertas por `owner_id`, detecção de contradições `RuleContradictionDetector` (`422 LOGICAL_CONTRADICTION`), persistência transacional de `mn_idempotency_record` (`Idempotency-Key`, SHA-256 canônico, TTL 24h, `409 IDEMPOTENCY_CONFLICT` em payload divergente), permissão de nomes iguais a presets sem interferir em `mn_preset_filter`, reavaliação imediata contra `RadarSnapshotReadPort.findAllCurrentSnapshots()` (0 chamadas externas) após criação/edição e exclusão com limpeza automática de `mn_monitor_preference.selected_filter_ids` preservando demais filtros
- [ ] T049 [US3] Implementar DTOs `RuleConditionDto.java`, `CustomAlertUpsertRequestDto.java`, `CustomAlertResponseDto.java` e `CustomAlertListResponseDto.java` (`@Valid`, `additionalProperties: false`, `DecimalString`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/dto/` e CRUD completo (`GET`/`POST /api/v1/monitor/filters/custom`, `GET`/`PUT`/`DELETE /api/v1/monitor/filters/custom/{alertId}`) em `backend/src/main/java/com/cryptostocks/monitor/adapter/in/web/CustomAlertController.java`
- [ ] T050 [P] [US3] Implementar hook `useCustomAlerts.ts` em `frontend/src/features/monitor/hooks/useCustomAlerts.ts` consumindo `builder-schema` e operações CRUD com geração/preservação de `Idempotency-Key` UUID v4 por submissão e invalidação imediata das queries do feed e da aba `Customizados`
- [ ] T051 [P] [US3] Implementar `CustomAlertBuilderForm.tsx` em `frontend/src/features/monitor/components/CustomAlertBuilderForm.tsx` guiado por `BuilderSchemaResponse` com campos dinâmicos para os 8 indicadores em lógica `E (AND)`, seletores fechados de ícones `lucide-react` e tokens de cor conformes `DESIGN.md` (`EMERALD`, `CYAN`, `AMBER`, `ROSE`, `SLATE`, `ZINC` — zero matizes violeta `OKLCH 270°–330°`), validação visual espelhando `@Valid`, feedback imediato de contradições RFC 9457 via `ProblemDetailAlert` + `error-state-shake` (foco automático no 1º campo inválido) e confirmação tátil `ClickSpark-TS-TW` + `success-check`
- [ ] T052 [US3] Implementar `CustomAlertManagerModal.tsx` em `frontend/src/features/monitor/components/CustomAlertManagerModal.tsx` (receita `modal` com focus trap/`ESC`, listagem exclusiva de `Customizados`, criação/edição via `CustomAlertBuilderForm` e diálogo de confirmação explícita antes de `DELETE`), conectando o controle `+ Visualizar e cadastrar alertas` em `frontend/src/features/monitor/pages/RadarMonitorPage.tsx` e a aba `Customizados` em `frontend/src/features/monitor/components/FilterSelectorPanel.tsx`

**Checkpoint**: User Stories 1, 2 e 3 funcionais e testáveis de forma independente (construtor dinâmico `AND`, validação de contradições, idempotência e reavaliação imediata).

---

## Phase 6: User Story 4 - Persistência Direta de Alertas Customizados e Preferências do Monitor (Priority: P3)

**Goal**: Garantir persistência íntegra na base única da instância (`mn_monitor_preference`, `mn_idempotency_record`, `mn_custom_alert`) com isolamento `owner_id` + `FORCE ROW LEVEL SECURITY` pronto para login futuro, restauração completa de modo/filtros/som entre sessões e proteção transacional contra duplicação em retentativas via `Idempotency-Key` preservando integralmente o formulário do usuário.

**Independent Test**: Criar/editar/selecionar alertas customizados e alternar modo e som, recarregar a aplicação em aba limpa sem `localStorage` confirmando restauração fiel do PostgreSQL, excluir alerta confirmando remoção definitiva, simular timeout após commit reenviando mesma `Idempotency-Key` (exatamente 1 alerta gravado, zero duplicatas), testar mesma chave com payload diferente (`409 IDEMPOTENCY_CONFLICT`) e comprovar isolamento RLS entre dois `owner_id` distintos.

### Tests for User Story 4 ⚠️

> **NOTE**: Escrever estes testes primeiro e confirmar falha antes da implementação correspondente.

- [ ] T053 [P] [US4] Criar teste de integração real com Testcontainers (`timescale/timescaledb:2.31.2-pg18` com papel não-superusuário `app_user` `NOBYPASSRLS`) em `backend/src/test/java/com/cryptostocks/monitor/integration/MonitorRlsIsolationIT.java` comprovando isolamento estrito entre `owner_id = A` e `owner_id = B` em `mn_custom_alert`, `mn_monitor_preference`, `mn_idempotency_record`, `mn_alert_event` e `mn_active_alert_state`, negação de escrita (`permission denied`) em `mn_preset_filter`, e isolamento de escrita via `SET LOCAL ROLE monitor_evaluator`
- [ ] T054 [P] [US4] Criar teste de integração real com Testcontainers em `backend/src/test/java/com/cryptostocks/monitor/integration/MonitorIdempotencyAndReevaluationIT.java` validando persistência de `mn_monitor_preference`, retentativa idempotente com mesma `Idempotency-Key` e mesmo payload (retorno original `201`/`200` com exatamente 1 alerta criado), rejeição `409 IDEMPOTENCY_CONFLICT` em payload divergente, rejeição `409 OPTIMISTIC_LOCK_CONFLICT` em `@Version` obsoleta e reavaliação imediata após edição
- [ ] T055 [US4] Endurecer retomada de erro e preservação integral do formulário/estado entre reloads em `frontend/src/features/monitor/hooks/useMonitorPreferences.ts`, `frontend/src/features/monitor/hooks/useCustomAlerts.ts`, `frontend/src/features/monitor/components/CustomAlertBuilderForm.tsx` e `frontend/src/features/monitor/pages/RadarMonitorPage.tsx` (reutilização automática da mesma `Idempotency-Key` em timeout, aviso claro + botão `Tentar novamente` via `toast`/`banner-stacking` e confirmação visual de restauração fiel do PostgreSQL sem dependência de `localStorage`)

**Checkpoint**: Todas as 4 User Stories (`US1`–`US4`) completas, persistidas com RLS + idempotência e testáveis de forma independente.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Acabamento óptico final (`impeccable`), higiene operacional de idempotência/observabilidade e validação integral de conformidade (`G1`–`G8`, pirâmide G7 e cenários `V1`–`V5` de `quickstart.md`).

- [ ] T056 [P] Executar auditoria visual, responsividade Desktop/Mobile e acessibilidade WCAG 2.1 AA (`impeccable` `audit`/`polish`/`harden`) nos componentes em `frontend/src/features/monitor/` verificando contraste Dark/Light, 7 estados interativos completos, piso tipográfico `>= 13px`, *sentence case*, `prefers-reduced-motion`, navegação por teclado/`ESC`, zero emojis como ícone, zero violeta `OKLCH 270°–330°`, zero injeção HTML bruta no DOM e zero `@hugeicons`/GSAP vazados conforme `DESIGN.md`
- [ ] T057 [P] Implementar rotina de limpeza de registros expirados (`expires_at < NOW()`) de `mn_idempotency_record`, revisar sanitização de logs (`TextSanitizerPort.sanitizeForLog`) e métricas de latência de ciclo (`< 250ms` p95) em `backend/src/main/java/com/cryptostocks/monitor/application/service/ManageCustomAlertService.java` e validar restrição do Actuator (`health`/`info`) em `backend/src/main/resources/application.yml`
- [ ] T058 Executar a suíte completa de verificação automatizada (unitários `AlertRuleEvaluatorTest`/`RuleContradictionDetectorTest`/`AlertTransitionReconcilerTest`, `MonitorArchitectureTest`, `MonitorEventListenerIT`, `MonitorRlsIsolationIT`, `MonitorIdempotencyAndReevaluationIT`, `MonitorFeedAndPreferenceWebTest`, `MonitorFilterControllerWebTest`, `CustomAlertControllerSecurityTest`, `npx tsc --noEmit`, `vitest run` em `frontend/src/features/monitor`, OWASP Dependency-Check, CycloneDX SBOM e `npm audit --audit-level=high`) e validar os cenários `V1`–`V5` documentados em `specs/003-monitor-alertas/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: Sem dependências internas ao `003` (assume pré-requisitos upstream `007 shared` e `002 radar :: api` disponíveis).
- **Phase 2 (Foundational)**: Depende de Phase 1 (`T001`–`T005`) — **BLOQUEIA** todas as User Stories (`Phase 3`–`Phase 6`).
  - Migrações `T006` → `T007` → `T008` → `T009` → `T010` → `T011` executam estritamente em ordem sequencial (`V030`..`V035`).
  - Modelos/serviços puros de domínio e adaptadores base (`T012`–`T022`, incluindo `MonitorPreferenceJpaEntity`/`IdempotencyRecordJpaEntity` em `T020`) podem rodar em paralelo após `T002`, respeitando que `T015`/`T016` dependem de `T012`–`T014` e `T021`/`T022` validam os artefatos de domínio/fronteira.
- **Phase 3 (US1 — P1 🎯 MVP)**: Depende de Phase 2 completa; sem dependência de outras User Stories.
- **Phase 4 (US2 — P1)**: Depende de Phase 2 completa; integra o `FilterSelectorPanel` na página `RadarMonitorPage` da US1 (`T044`), mantendo backend e testes isolados independentes.
- **Phase 5 (US3 — P2)**: Depende de Phase 2 completa (incluindo `IdempotencyRecord` já pronto em `T020`); integra o botão `+` e a aba `Customizados` na UI de US1/US2 (`T052`), mantendo CRUD, validação de contradições, idempotência e reavaliação imediata testáveis de forma independente.
- **Phase 6 (US4 — P3)**: Depende de Phase 2 completa e valida ponta a ponta RLS, idempotência e restauração direta do PostgreSQL sobre US1–US3.
- **Phase 7 (Polish)**: Depende da conclusão de todas as User Stories desejadas (`Phase 3`–`Phase 6`).

### Within Each User Story

- Testes (`T023`–`T025`, `T037`–`T038`, `T045`–`T046`, `T053`–`T054`) escritos primeiro (falhando antes da implementação).
- Entidades JPA e portas/adaptadores de persistência antes dos serviços de aplicação (`application/service`).
- Serviços de aplicação antes dos controllers REST (`adapter/in/web`).
- Hooks de API/estado antes dos componentes e integração na página `RadarMonitorPage.tsx`.

### Parallel Opportunities

- **Phase 1**: `T002`, `T003`, `T004`, `T005` em paralelo após `T001`.
- **Phase 2**: `T012`, `T013`, `T014`, `T017`, `T018`, `T019`, `T020` em paralelo durante/após `V030`–`V035`; em seguida `T015`, `T016`, `T021`, `T022` em paralelo.
- **Phase 3 (US1)**: `T023`, `T024`, `T025` (testes), `T026`, `T027` (persistência), `T030` (serviços de leitura/preferências), `T032`, `T033`, `T034` (hooks e componentes UI independentes) em paralelo.
- **Phase 4 (US2)**: `T037`, `T038`, `T039`, `T042`, `T043` em paralelo.
- **Phase 5 (US3)**: `T045`, `T046`, `T047`, `T050`, `T051` em paralelo.
- **Phase 6 (US4)**: `T053`, `T054` em paralelo antes de `T055`.
- **Phase 7 (Polish)**: `T056`, `T057` em paralelo antes da verificação final `T058`.

---

## Parallel Example: User Story 1

```text
# Lançar testes de US1 em paralelo (TDD):
T023 [P] [US1] backend/src/test/java/com/cryptostocks/monitor/integration/MonitorEventListenerIT.java
T024 [P] [US1] backend/src/test/java/com/cryptostocks/monitor/web/MonitorFeedAndPreferenceWebTest.java
T025 [P] [US1] frontend/src/features/monitor/__tests__/MonitorFeedList.test.tsx + useAlertSoundCue.test.ts

# Lançar persistência e leitura backend em paralelo:
T026 [P] [US1] backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/entity/{AlertEvent,ActiveAlertState,EvaluationCycleCheckpoint}JpaEntity.java
T027 [P] [US1] backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/*PersistenceAdapter.java
T030 [P] [US1] backend/src/main/java/com/cryptostocks/monitor/application/service/{MonitorFeedQueryService,MonitorQuickChartService,ManageMonitorPreferenceService}.java

# Lançar hooks e componentes independentes do frontend em paralelo:
T032 [P] [US1] frontend/src/features/monitor/hooks/{useMonitorFeed,useMonitorPreferences,useAlertSoundCue}.ts
T033 [P] [US1] frontend/src/shared/components/QuickChartModal.tsx
T034 [P] [US1] frontend/src/features/monitor/components/{MonitorToolbar,MonitorEmptyState}.tsx
```

## Parallel Example: User Story 3

```text
# Lançar testes de segurança/contrato e UI de US3 em paralelo:
T045 [P] [US3] backend/src/test/java/com/cryptostocks/monitor/web/CustomAlertControllerSecurityTest.java
T046 [P] [US3] frontend/src/features/monitor/__tests__/CustomAlertBuilderForm.test.tsx

# Lançar persistência backend e construtor dinâmico frontend em paralelo:
T047 [P] [US3] backend/src/main/java/com/cryptostocks/monitor/adapter/out/persistence/CustomAlertPersistenceAdapter.java
T050 [P] [US3] frontend/src/features/monitor/hooks/useCustomAlerts.ts
T051 [P] [US3] frontend/src/features/monitor/components/CustomAlertBuilderForm.tsx
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir **Phase 1: Setup** (`T001`–`T005`).
2. Concluir **Phase 2: Foundational** (`T006`–`T022`) — garante Flyway `V030`–`V035`, RLS, entidades base, domínio puro `BigDecimal`, `AlertRuleEvaluator`, `RuleContradictionDetector` e portões ArchUnit/Modulith.
3. Concluir **Phase 3: User Story 1** (`T023`–`T036`).
4. **PARAR e VALIDAR**: executar `MonitorEventListenerIT`, `MonitorFeedAndPreferenceWebTest`, `MonitorArchitectureTest`, `MonitorFeedList.test.tsx`, `useAlertSoundCue.test.ts` e cenários `V1` + `V3` de `specs/003-monitor-alertas/quickstart.md` para aprovar o MVP (feeds `Real Time`/`Business`, ciclo `5m` sem chamadas externas duplicadas, stablecoins *risk-off*, preferências persistidas, som 1-clique e `QuickChartModal` `USD`).

### Incremental Delivery

1. **Setup + Foundational** (`T001`–`T022`) → Base hexagonal, banco e motor de regras prontos.
2. **+ US1 (MVP)** (`T023`–`T036`) → Monitor operacional 24/7 com `Real Time`, `Business`, *risk-off*, preferências `GET`/`PUT` e `QuickChartModal` `USD`.
3. **+ US2** (`T037`–`T044`) → Catálogo de 13 presets por horizonte operacional, multi-filtro `OR` e resiliência isolada de detalhes (`Tentar novamente`).
4. **+ US3** (`T045`–`T052`) → Construtor dinâmico de alertas customizados em lógica `AND`, idempotência transacional (`Idempotency-Key`), bloqueio de contradições RFC 9457 e reavaliação imediata.
5. **+ US4** (`T053`–`T055`) → Validação real de isolamento RLS, conflitos otimistas/idempotência e endurecimento de retomada no frontend.
6. **+ Polish** (`T056`–`T058`) → Auditoria visual `impeccable` WCAG 2.1 AA, limpeza de expirados e validação ponta a ponta G1–G8 + Supply Chain.

### Parallel Team Strategy

Com 2–3 engenheiros após a conclusão conjunta de **Phase 1** e **Phase 2**:
- **Dev A (Backend/Frontend US1)**: `T023`–`T036` (Feed `5m`, listener Modulith, preferências, `QuickChartModal` e `RadarMonitorPage`).
- **Dev B (US2)**: `T037`–`T044` (Presets, endpoint isolado de detalhes em cache Caffeine e `FilterSelectorPanel`/`FilterDetailsPopover`).
- **Dev C (US3 → US4)**: `T045`–`T055` (Construtor `AND`, CRUD sanitizado com `Idempotency-Key`, testes RLS e idempotência).

---

## Notes

- Tarefas `[P]` atuam em arquivos distintos sem dependência de tarefas incompletas.
- Etiquetas `[US1]`–`[US4]` garantem rastreabilidade 1-para-1 com `specs/003-monitor-alertas/spec.md` e aparecem exclusivamente nas fases de User Story.
- Todas as colunas restritas das 7 tabelas (`mn_preset_filter`, `mn_custom_alert`, `mn_alert_event`, `mn_active_alert_state`, `mn_monitor_preference`, `mn_idempotency_record`, `mn_evaluation_cycle_checkpoint`) e do contrato `RuleCondition` possuem citação explícita a `specs/003-monitor-alertas/data-model.md`.
- Qualquer nova migração futura após o bloco primário `V030`–`V039` deve utilizar sub-versões Flyway (`V039_1__...`, `V039_2__...`), jamais invadindo faixas de outros módulos (`V040+`).
