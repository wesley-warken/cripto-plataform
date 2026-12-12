# Implementation Plan: Radar Monitor e Alertas Personalizados

**Branch**: `003-monitor-alertas` | **Date**: 2026-11-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/003-monitor-alertas/spec.md`

## Summary

O módulo **Radar → Monitor e Alertas Personalizados (`003-monitor-alertas`)** entrega vigilância técnica contínua 24/7 sobre o universo **Top 250 criptomoedas** (incluindo stablecoins como sinal heurístico *risk-off*) com **zero chamadas externas duplicadas**: um listener Spring Modulith (`@ApplicationModuleListener`) reage a cada ciclo de 5 minutos publicado por `002-radar-cripto` (`RadarCycleCompletedEvent`), lê os snapshots já calculados via porta pública `RadarSnapshotQueryPort` e avalia deterministicamente em Java puro (`BigDecimal`, zero `double`/`float`) tanto os **13 presets curados** (`Day Trade 1h`, `Swing Trade 4h`, `Position Trade Diário/Semanal`) quanto os **alertas customizados** em lógica **E (AND)** com detector estático de contradições. Os resultados alimentam dois feeds alternáveis — **Real Time** (hipertabela TimescaleDB com retenção de 30 dias, destaque visual discreto e alerta sonoro opcional em 1 clique desligado por padrão via Web Audio API) e **Business** (estados ativos persistentes com saída automática) — acompanhados de endpoint isolado de detalhes de filtro com recuperação graciosa (`Tentar novamente`), persistência idempotente em PostgreSQL 18 com `owner_id` + RLS pronta para login futuro, sanitização estrita OWASP ASVS L2 e inspeção rápida de gráfico compartilhada (`TradingView Lightweight Charts v5`) preservando `USD` e postura estritamente informativa.

## Technical Context

**Language/Version**: Backend **Java 25 LTS** (Eclipse Temurin, Virtual Threads habilitadas) · Frontend **TypeScript 7.0.2** (`strict: true`, zero `any`) + **React 19.3.1**

**Primary Dependencies**:
- **Backend**: Spring Boot `4.1.3` (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jackson 3 `tools.jackson.*`, Jakarta EE 11), Spring Modulith `2.1.2` (`spring-modulith-starter-core`, `spring-modulith-starter-jpa`), `spring-boot-starter-flyway` + Flyway `13.13.0` (`flyway-database-postgresql`), Caffeine `3.3.1` via Spring Cache (pronto para perfil `redis`), Bucket4j `8.22.0` (`bucket4j_jdk17-core`), OWASP Java HTML Sanitizer `20261110.1`, OpenAPI `3.1` + RFC 9457 (`ProblemDetail`). *(Zero clientes HTTP externos próprios no módulo `monitor`: reuso integral de `002-radar-cripto` via `RadarSnapshotQueryPort` + `RadarCycleCompletedEvent`.)*
- **Frontend**: Vite `8.4.0` (`@vitejs/plugin-react@^6.0.0`), Tailwind CSS `4.3.5` (`@tailwindcss/vite`), React Router `8.5.3`, TanStack Query `5.108.4`, TradingView Lightweight Charts `5.3.0` (componente compartilhado `QuickChartModal` com `002-radar-cripto`), `IndicadoresLayout` compartilhado com `002` (sub-aba #1 `Monitor` + `Tela cheia`), Web Audio API nativa do navegador.

**Storage**: **PostgreSQL 18** + **TimescaleDB 2.31.2** (`timescale/timescaledb:2.31.2-pg18`), migrações exclusivas **Flyway `V030`–`V039`** (`V030`–`V035` em uso, 4 slots livres `V036`–`V039`; **política oficial de evolução pós-faixa**: uma vez esgotado o bloco primário `V030`–`V039`, novas migrações do módulo `monitor` **DEVEM** utilizar sub-versões Flyway `V039_1__...`, `V039_2__...` e **nunca** invadir a faixa de outro módulo como `V040+`), com `ddl-auto=validate` e `open-in-view=false`. Tabelas prefixadas `mn_*`: `mn_preset_filter` (13 presets curados, `SELECT`-only em runtime), `mn_custom_alert` (`JSONB` + GIN + `owner_id` + `FORCE ROW LEVEL SECURITY`), `mn_alert_event` (hipertabela TimescaleDB particionada em chunks de 7 dias, compressão após 7 dias, retenção 30 dias `>= 24h`), `mn_active_alert_state` (`Business` com remoção automática), `mn_monitor_preference` (`owner_id` + RLS), `mn_idempotency_record` (`owner_id` + RLS), `mn_evaluation_cycle_checkpoint`. Precisão decimal estrita `NUMERIC(20,8)` / `NUMERIC(28,8)` / `NUMERIC(10,4)` e timestamps em `TIMESTAMPTZ` UTC.

**Testing**: JUnit 5 + AssertJ (unitários puros de domínio: `BigDecimal`, `AlertRuleEvaluator`, `RuleContradictionDetector`, `AlertTransitionReconciler`), **Testcontainers `2.0.5`** (`timescale/timescaledb:2.31.2-pg18` + Flyway real + testes de RLS + `EventPublicationRegistry`), MockMvc + Spring Security Test (headers OWASP, XSS/sanitização, RFC 9457, `Idempotency-Key`, Bucket4j `429`), **Spring Modulith `ApplicationModules.verify()`** + **ArchUnit `1.5.1`**, Frontend `tsc --noEmit` + **Vitest `5.1.2`** + Testing Library, **OWASP Dependency-Check `13.0.0`** + **CycloneDX SBOM** + `npm audit`.

**Target Platform**: Aplicação Web responsiva (Desktop e Mobile retrato/paisagem, navegadores modernos com suporte a ES2023/Web Audio API) executada sobre Linux/Docker (backend JVM 25 stateless + PostgreSQL 18/TimescaleDB + SPA estática/Vite).

**Project Type**: Monólito Modular Web Full-Stack (módulo de domínio `com.cryptostocks.monitor` integrado ao backend Spring Modulith e feature `frontend/src/features/monitor/` na SPA React).

**Performance Goals**:
- Avaliação completa de 1 ciclo de 5 minutos (Top 250 ativos × 13 presets + até 50 alertas customizados do titular): **`< 250 ms` p95** em memória/JDBC em lote.
- Leitura de feed (`GET /api/v1/monitor/feed`) e troca de filtros (`SC-002`): **`< 150 ms` p95** no backend (`< 3s` ponta a ponta na UI sem reload), com curto-circuito `304 Not Modified` via `ETag`.
- Criação/edição + reavaliação imediata de alerta customizado: **`< 300 ms` p95**.

**Constraints**:
- **Zero chamadas HTTP externas duplicadas** às fontes gratuitas (`Clarificação 1`, Gate G5).
- **Zero `double`/`float`** em todo o módulo e banco (`Gate G2`, NON-NEGOTIABLE).
- **Acesso aberto na Fase 1** com `owner_id UUID NOT NULL` + `FORCE ROW LEVEL SECURITY` pronta para login JWT/OAuth2 na Fase 2 (`Clarificação 2`, Gate G3, NON-NEGOTIABLE).
- **Sanitização estrita OWASP** em textos livres (`Name`/`Description`), zero `dangerouslySetInnerHTML`, zero expressões dinâmicas (`SpEL`/scripts) nas regras (`Gate G4`, NON-NEGOTIABLE).
- **Postura estritamente informativa e não-custodial** em todas as telas, tooltips e respostas da API (`Gate G8`, NON-NEGOTIABLE).
- **Preservação explícita de stablecoins** (`USDT`, `USDC`, `PYUSD`) como sinal heurístico *risk-off* (`FR-015`, `SC-006`) e preservação da moeda preferencial (`USD` padrão) no gráfico rápido (`FR-016`).

**Scale/Scope**: Universo **Top 250 criptomoedas** 24/7 em cadência de **5 minutos** (`~288 ciclos/dia`); 13 presets curados em 3 perfis operacionais; até 50 alertas customizados e até 10 condições `AND` por alerta por titular; até 30 filtros selecionados simultaneamente; retenção de 30 dias em `mn_alert_event` (`~50k–200k` linhas/mês comprimidas em TimescaleDB); 8 caminhos (12 operações REST) sob `/api/v1/monitor/**`.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Design (Antes da Fase 0)

| Gate | Princípio Constitucional | Status | Evidência de Conformidade Pré-Design |
| --- | --- | --- | --- |
| **G1** | Fronteiras Modulares (Spring Modulith) e Pureza Hexagonal | **PASS** | Módulo exclusivo `com.cryptostocks.monitor` com camadas `api`, `domain`, `application`, `adapter` (`in/web`, `in/event`, `out/persistence`, `out/radar`). Zero acesso SQL ou JPA a tabelas `rd_*`/`sh_*`; integração restrita a `RadarCycleCompletedEvent`, `RadarSnapshotQueryPort` e portas de `shared`. |
| **G2** | Precisão Financeira, Temporal e PostgreSQL/Flyway | **PASS** | Uso exclusivo de `BigDecimal` (`MathContext(20, HALF_EVEN)`) em Java e `NUMERIC(20,8)`/`NUMERIC(28,8)`/`NUMERIC(10,4)` no PostgreSQL; `Instant`/`TIMESTAMPTZ` UTC; Flyway exclusivo `V030`–`V039` (`V030`–`V035` usados, 4 slots livres; pós-faixa via sub-versões `V039_1__...`, `V039_2__...`, sem cruzar faixas de outros módulos) com `ddl-auto=validate`; cache Caffeine via Spring Cache pronto para Redis. |
| **G3** | Fronteira de Titularidade (`owner_id`) e Prontidão para Login | **PASS** | Tabelas pessoais (`mn_custom_alert`, `mn_monitor_preference`, `mn_idempotency_record`) com `owner_id UUID NOT NULL` + RLS; `mn_alert_event` e `mn_active_alert_state` com RLS escopada (`PRESET` global vs. `CUSTOM` por `owner_id`); acesso aberto via `OwnerContextPort` na Fase 1, pronto para JWT/OAuth2 na Fase 2. |
| **G4** | Hardening OWASP ASVS, Zero JPA na API e Segurança de I/O | **PASS** | Spring Security 7 ativo com headers estritos, CORS por allowlist, Actuator restrito, DTOs `record` + `@Valid`, sanitização OWASP em `name`/`description`, allowlist de `sort`, Bucket4j, RFC 9457 `ProblemDetail`, zero `SpEL` em regras e zero chamadas HTTP de saída (elimina superfície SSRF no módulo). |
| **G5** | Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa | **PASS** | 100% reuso do ciclo de 5 min do `002-radar-cripto` (0 chamadas externas duplicadas), preservação de estado válido sob `stale = true`, e isolamento de falha de detalhes de filtro via endpoint dedicado com `Tentar novamente`. |
| **G6** | Engenharia Java/Spring Boot, Frontend React/TS e OpenAPI 3.1 | **PASS** | Java 25 LTS (`record`, `sealed interface`, injeção por construtor, `@Transactional(readOnly = true)` em leituras, controllers enxutos); React `19.3.1` + TypeScript `7.0.2` (`strict`) + Vite `8.4.0` + Tailwind CSS `4.3.5` sincronizados por OpenAPI 3.1 sem `dangerouslySetInnerHTML`, com moeda `USD` preservada e responsividade Desktop/Mobile. |
| **G7** | Pirâmide de Testes e Supply Chain | **PASS** | Cobertura planejada em unitários puros, Testcontainers `2.0.5` (PG18/TimescaleDB `2.31.2`) + Flyway + RLS, MockMvc/Security/Bucket4j, `ApplicationModules.verify()` + ArchUnit `1.5.1`, Vitest + `tsc --noEmit`, OWASP Dependency-Check + CycloneDX SBOM. |
| **G8** | Postura Estritamente Informativa e Não-Custodial | **PASS** | Avisos não-consultivos obrigatórios no feed, detalhes de filtros e gráfico rápido; proibição de linguagem imperativa de compra/venda; escopo 100% não-custodial sem credenciais de corretoras. |

### Revalidação Pós-Design (Após Fase 1: `data-model.md`, `contracts/*`, `quickstart.md`)

| Gate | Status Pós-Design | Evidência Concreta Verificada nos Artefatos de Fase 1 |
| --- | --- | --- |
| **G1** | **PASS** | [contracts/modulith-api.md](./contracts/modulith-api.md) trava `@ApplicationModule(displayName = "Monitor & Alerts", allowedDependencies = {"shared", "radar :: api"})` (zero dependência direta de `platform`, usando `shared.port.CurrencyPreferencePort` via DIP) e `@NamedInterface("api")` em `monitor.api`; [data-model.md](./data-model.md) confirma zero FKs/JOINs para tabelas de outros módulos; ArchUnit `1.5.1` valida ausência de Spring/JPA em `monitor.domain` e ausência de clientes HTTP em todo `monitor`. |
| **G2** | **PASS** | [data-model.md](./data-model.md) especifica `V030`–`V035` no bloco primário `V030`–`V039` (4 slots livres `V036`–`V039`; política pós-faixa via sub-versões Flyway `V039_1__...`, `V039_2__...`, sem cruzar faixas) com `NUMERIC(20,8)`/`NUMERIC(28,8)` e `TIMESTAMPTZ` UTC; [contracts/openapi.yaml](./contracts/openapi.yaml) usa `DecimalString` (`format: decimal`, `pattern: '^-?\d+(\.\d+)?$'`) para zero perda IEEE-754; hipertabela `mn_alert_event` possui compressão 7d e retenção 30d; cache `monitor:preset-details` opera atrás de Spring Cache/Caffeine. |
| **G3** | **PASS** | `V035__monitor_rls_policies.sql` em [data-model.md](./data-model.md) ativa `ENABLE/FORCE ROW LEVEL SECURITY` em `mn_custom_alert`, `mn_monitor_preference`, `mn_idempotency_record`, `mn_alert_event` e `mn_active_alert_state`, com `REVOKE` de escrita em `mn_preset_filter` para `app_user` e isolamento validado em `MonitorRlsIsolationIT` ([quickstart.md](./quickstart.md)). |
| **G4** | **PASS** | [contracts/openapi.yaml](./contracts/openapi.yaml) define `security: []` (Fase 1 aberta via `owner_id` + RLS) e `components.securitySchemes.bearerAuth` (Fase 2 JWT/OAuth2), `additionalProperties: false` nos inputs, enums fechados (`AlertIcon`, `AlertColor`, `sort`), `Idempotency-Key` UUID v4 obrigatório em `POST`/`PUT`, RFC 9457 `ProblemDetail` canônico (`VALIDATION_ERROR`, `LOGICAL_CONTRADICTION`, `IDEMPOTENCY_CONFLICT`, `FILTER_DETAILS_UNAVAILABLE`, `RATE_LIMIT_EXCEEDED`); [research.md](./research.md) detalha OWASP Java HTML Sanitizer `20261110.1` e zero expressão dinâmica avaliada. |
| **G5** | **PASS** | Fluxo 100% dirigido por `RadarCycleCompletedEvent` + `RadarSnapshotQueryPort` (0 chamadas externas), checkpoint idempotente `mn_evaluation_cycle_checkpoint`, propagação de `stale`/`asOf` e isolamento de `GET /api/v1/monitor/filters/{filterId}/details` (`503 FILTER_DETAILS_UNAVAILABLE` + retry sem desmarcar filtro). |
| **G6** | **PASS** | OpenAPI 3.1 completa em [contracts/openapi.yaml](./contracts/openapi.yaml) com 8 caminhos / 12 operações tipadas sob `/api/v1/monitor/**`; `QuickChartModal` compartilhado usa Lightweight Charts `5.3.0` (`addSeries(CandlestickSeries, ...)`) e preserva `preferredCurrency` (`USD` padrão via `CurrencyPreferencePort`); alerta sonoro usa Web Audio API nativa sem violar CSP. |
| **G7** | **PASS** | [quickstart.md](./quickstart.md) define todos os comandos executáveis da pirâmide completa (unitários `BigDecimal`/contradições, Testcontainers PG18/TimescaleDB + RLS, MockMvc XSS/headers/429/idempotência, `ApplicationModules.verify()` + ArchUnit, `tsc --noEmit` + Vitest, OWASP Dependency-Check + CycloneDX + `npm audit`). |
| **G8** | **PASS** | Campo obrigatório `disclaimer` em `MonitorFeedResponse`, `PresetFilterListResponse`, `FilterDetailsResponse` e `QuickChartResponse` ([contracts/openapi.yaml](./contracts/openapi.yaml)); todos os 13 presets em [data-model.md](./data-model.md) usam terminologia puramente descritiva/heurística com `riskNotes` explícitas. |

## Project Structure

### Documentation (this feature)

```text
specs/003-monitor-alertas/
├── plan.md                      # Este arquivo (saída de /speckit-plan)
├── research.md                  # Saída Fase 0 — decisões técnicas e alternativas avaliadas
├── data-model.md                # Saída Fase 1 — tabelas mn_*, Flyway V030–V039, JSONB, RLS e máquina de estados
├── quickstart.md                # Saída Fase 1 — cenários e comandos executáveis de validação ponta a ponta
├── contracts/
│   ├── openapi.yaml             # Saída Fase 1 — contrato REST OpenAPI 3.1 (/api/v1/monitor/**)
│   └── modulith-api.md          # Saída Fase 1 — contrato Spring Modulith (eventos e portas com 002 radar e shared)
└── tasks.md                     # Saída Fase 2 (/speckit-tasks — NÃO criado por /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/
    │   │   └── monitor/
    │   │       ├── package-info.java                              # @ApplicationModule(displayName = "Monitor & Alerts", allowedDependencies = {"shared", "radar :: api"})
    │   │       ├── api/                                           # Contratos públicos @NamedInterface("api")
    │   │       │   ├── package-info.java                          # @NamedInterface("api")
    │   │       │   ├── MonitorAlertTriggeredEvent.java
    │   │       │   └── MonitorSummaryQueryPort.java
    │   │       ├── domain/                                        # Java 25 puro — ZERO Spring / JPA / Jackson / HTTP
    │   │       │   ├── model/
    │   │       │   │   ├── AlertColor.java
    │   │       │   │   ├── AlertEvent.java
    │   │       │   │   ├── AlertIcon.java
    │   │       │   │   ├── ActiveAlertState.java
    │   │       │   │   ├── AssetSnapshotView.java
    │   │       │   │   ├── CustomAlert.java
    │   │       │   │   ├── EvaluationOutcome.java                 # sealed interface: Matched | NotMatched | InsufficientData
    │   │       │   │   ├── FilterOrigin.java
    │   │       │   │   ├── IndicatorType.java
    │   │       │   │   ├── MonitorMode.java
    │   │       │   │   ├── MonitorPreference.java
    │   │       │   │   ├── OperationalProfile.java
    │   │       │   │   ├── PresetFilter.java
    │   │       │   │   └── RuleCondition.java                     # sealed interface tipada para os 8 indicadores
    │   │       │   └── service/
    │   │       │       ├── AlertRuleEvaluator.java                # Motor determinístico AND (BigDecimal)
    │   │       │       ├── AlertTransitionReconciler.java         # Máquina de estados Real Time vs Business
    │   │       │       ├── BigDecimalInterval.java                # Álgebra exata de intervalos decimais
    │   │       │       └── RuleContradictionDetector.java         # Detector estático de contradição lógica AND
    │   │       ├── application/
    │   │       │   ├── port/
    │   │       │   │   ├── in/
    │   │       │   │   │   ├── EvaluateMonitorCycleUseCase.java
    │   │       │   │   │   ├── GetFilterDetailsUseCase.java
    │   │       │   │   │   ├── GetMonitorQuickChartUseCase.java
    │   │       │   │   │   ├── ListAlertFiltersUseCase.java
    │   │       │   │   │   ├── ManageCustomAlertUseCase.java
    │   │       │   │   │   ├── ManageMonitorPreferenceUseCase.java
    │   │       │   │   │   └── QueryMonitorFeedUseCase.java
    │   │       │   │   └── out/
    │   │       │   │       ├── ActiveAlertStateRepositoryPort.java
    │   │       │   │       ├── AlertEventRepositoryPort.java
    │   │       │   │       ├── CustomAlertRepositoryPort.java
    │   │       │   │       ├── CycleCheckpointRepositoryPort.java
    │   │       │   │       ├── IdempotencyRecordRepositoryPort.java
    │   │       │   │       ├── MonitorPreferenceRepositoryPort.java
    │   │       │   │       ├── PresetFilterRepositoryPort.java
    │   │       │   │       └── RadarSnapshotReadPort.java
    │   │       │   └── service/
    │   │       │       ├── EvaluateMonitorCycleService.java
    │   │       │       ├── FilterDetailsQueryService.java         # @Cacheable("monitor:preset-details")
    │   │       │       ├── ManageCustomAlertService.java          # Sanitização + contradição + idempotência + reavaliação imediata
    │   │       │       ├── ManageMonitorPreferenceService.java
    │   │       │       ├── MonitorFeedQueryService.java           # @Transactional(readOnly = true)
    │   │       │       └── MonitorQuickChartService.java
    │   │       └── adapter/
    │   │           ├── in/
    │   │           │   ├── event/
    │   │           │   │   └── RadarCycleCompletedEventListener.java  # @ApplicationModuleListener
    │   │           │   └── web/
    │   │           │       ├── CustomAlertController.java
    │   │           │       ├── MonitorFeedController.java
    │   │           │       ├── MonitorFilterController.java
    │   │           │       ├── MonitorPreferenceController.java
    │   │           │       ├── MonitorQuickChartController.java
    │   │           │       └── dto/                               # Immutable Java records + @Valid
    │   │           └── out/
    │   │               ├── persistence/
    │   │               │   ├── entity/                            # @Entity JPA isoladas (mn_*)
    │   │               │   ├── repository/                        # Spring Data JPA repositories
    │   │               │   ├── mapper/                            # Domínio <-> JPA + JSONB Jackson 3
    │   │               │   └── *PersistenceAdapter.java
    │   │               └── radar/
    │   │                   └── RadarSnapshotQueryAdapter.java     # Adapta RadarSnapshotQueryPort (findAllCurrentSnapshots / findCurrentSnapshotBySymbol / findInlineChartData)
    │   └── resources/
    │       └── db/migration/
    │           ├── V030__monitor_schema_core.sql
    │           ├── V031__monitor_seed_presets.sql
    │           ├── V032__monitor_alert_event_hypertable.sql
    │           ├── V033__monitor_active_state_and_cycle_log.sql
    │           ├── V034__monitor_preferences_and_idempotency.sql
    │           └── V035__monitor_rls_policies.sql
    └── test/java/com/cryptostocks/monitor/
        ├── MonitorArchitectureTest.java                           # ArchUnit + fronteira hexagonal/zero HTTP
        ├── domain/
        │   ├── AlertRuleEvaluatorTest.java
        │   ├── AlertTransitionReconcilerTest.java
        │   └── RuleContradictionDetectorTest.java
        ├── integration/
        │   ├── MonitorEventListenerIT.java                        # Testcontainers PG18/TimescaleDB + Modulith event
        │   ├── MonitorIdempotencyAndReevaluationIT.java
        │   └── MonitorRlsIsolationIT.java
        └── web/
            └── CustomAlertControllerSecurityTest.java             # MockMvc + OWASP headers + XSS + 422 + 429

frontend/
└── src/
    ├── shared/components/
    │   └── QuickChartModal.tsx                                    # Modal gráfico inline compartilhado com 002 (Lightweight Charts v5)
    └── features/monitor/
        ├── api/
        │   ├── monitorApi.ts                                      # Cliente tipado derivado de contracts/openapi.yaml
        │   └── monitorTypes.ts                                    # Tipos strict sincronizados com OpenAPI 3.1
        ├── hooks/
        │   ├── useMonitorFeed.ts                                  # TanStack Query + ETag/304 + destaque novos eventos + relógio relativo 15s
        │   ├── useMonitorPreferences.ts                           # Persistência modo/filtros/som (off por padrão)
        │   ├── useFilterDetails.ts                                # Query isolada com recuperação graciosa e retry manual
        │   ├── useCustomAlerts.ts                                 # CRUD + preservação de Idempotency-Key em retentativas
        │   └── useAlertSoundCue.ts                                # Web Audio API chime discreto condicionado a soundAlertEnabled
        ├── components/
        │   ├── MonitorToolbar.tsx                                 # Alternador Real Time/Business, toggle som 1-clique, botão +
        │   ├── MonitorFeedList.tsx                                # Feed responsivo com stablecoin risk-off, Rank e ação gráfico rápido
        │   ├── MonitorEmptyState.tsx                              # Estado vazio informativo sem erro
        │   ├── FilterSelectorPanel.tsx                            # Abas Pré-definidos (3 perfis) e Customizados + seleção múltipla + Limpar
        │   ├── FilterDetailsPopover.tsx                           # Detalhes isolados com aviso amigável e botão Tentar novamente
        │   ├── CustomAlertManagerModal.tsx                        # Listagem, edição e exclusão com confirmação explícita
        │   └── CustomAlertBuilderForm.tsx                         # Formulário dinâmico multi-indicador (lógica E) + exibição de contradições
        ├── pages/
        │   └── RadarMonitorPage.tsx                               # Conteúdo da sub-aba #1 Monitor dentro do shell compartilhado IndicadoresLayout (002) com Tela cheia e aviso não-consultivo
        └── __tests__/
            ├── MonitorFeedList.test.tsx
            ├── FilterDetailsPopover.test.tsx
            ├── CustomAlertBuilderForm.test.tsx
            └── useAlertSoundCue.test.ts
```

**Structure Decision**: Adota a estrutura canônica do monólito modular Web Full-Stack (`backend/` Spring Modulith + `frontend/` React/Vite), alocando integralmente a Feature `003` em `backend/src/main/java/com/cryptostocks/monitor/` (arquitetura hexagonal pura sem `adapter/out/marketdata`), migrações disjuntas `V030`–`V035` no bloco primário `V030`–`V039` (4 slots livres `V036`–`V039`; após esgotamento do bloco primário, novas migrações **DEVEM** usar sub-versões Flyway `V039_1__...`, `V039_2__...` e jamais cruzar para faixas de outros módulos como `V040+`) e feature isolada `frontend/src/features/monitor/` reutilizando o componente compartilhado `QuickChartModal` de `frontend/src/shared/components/`.

## Complexity Tracking

Nenhuma violação constitucional identificada nos portões **G1–G8** (pré-design e pós-design); tabela mantida vazia conforme política de governança da Constituição.

| Violation | Why Needed | Simpler Alternative Rejected Because |
| --- | --- | --- |
| *(Nenhuma)* | — | — |
