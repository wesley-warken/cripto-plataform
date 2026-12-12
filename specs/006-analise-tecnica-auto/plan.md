# Implementation Plan: Análise Técnica Diária Automatizada (Cripto & Ações Americanas)

**Branch**: `006-analise-tecnica-auto` | **Date**: 2026-11-26 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/006-analise-tecnica-auto/spec.md`

## Summary

O módulo **Análise Técnica Diária Automatizada (`006-analise-tecnica-auto`)** entrega diariamente, a partir das **07:00 BRT**, uma bateria determinística de análises técnicas estruturadas para **Top 250 Cripto** (todos os dias, 24/7) e **Top 200 Ações Americanas** (dias úteis com pregão oficial NYSE/Nasdaq), reutilizando exclusivamente os dados OHLCV locais dos módulos `002 radar` (`CryptoMarketDataPort`) e `004 stocks` (`UsStocksMarketDataPort`) via APIs públicas Spring Modulith — com **zero chamadas externas duplicadas**.

A solução separa rigorosamente:
1. **Motor determinístico diário (`domain` em Java 25 puro com `BigDecimal` — zero Ta4j/Spring/JPA)**: calcula `SMA 20/50` e inclinação em `BigDecimal`, `Sentimento` (`Bullish`, `Neutro`, `Bearish`) + explicação para tooltip, detecção geométrica de padrões gráficos clássicos (ou `Nenhum` sem probabilidade/estágio artificiais), probabilidade determinística (`55%`–`92%`), `Estágio do Padrão` (`Emergente`, `Rompimento`, `Reteste`, `Histórico`) + explicação para tooltip, geometria de desenho (`JSONB`) e `Regiões Importantes` (`NUMERIC(20,8)`), publicando apenas o lote válido mais recente via **troca atômica `PROCESSING → PUBLISHED → SUPERSEDED`** que elimina leituras parciais pré-07:00 e preserva o último lote útil em fins de semana/feriados nos EUA.
2. **Listagem padronizada e filtragem combinável (`AND` entre colunas, `OR` dentro de `Estágio do Padrão`)**: 2 abas isoladas (`Cripto` e `Ações Americanas (Stocks)`) com 6 colunas padronizadas, busca parcial case-insensitive, limpeza em 1 clique e preservação independente de estado de filtros por aba durante a sessão.
3. **Visualização detalhada (`Ver análise`) e comentário sob demanda com fallback determinístico**: painel esquerdo desacoplado com **TradingView Lightweight Charts 5.3** anotado (suportes/resistências + `ISeriesPrimitive` do padrão + tela cheia em 1 clique com tratamento hierárquico de tecla `ESC` que fecha apenas a tela cheia preservando `Ver análise` e os filtros da tabela) e painel direito com comentário técnico em PT-BR via `AiAnalysisPort` (`Spring AI 2.0.2` Gemini Free / Ollama Local, protegido por Bucket4j e cacheado por lote no PostgreSQL com fallback determinístico automático e guardrail não-consultivo) acompanhado de `Regiões Importantes` e aviso permanente de caráter estritamente informativo.

## Technical Context

**Language/Version**: Backend **Java 25 LTS** (Eclipse Temurin `25.x`, Virtual Threads habilitadas) + Frontend **TypeScript 7.0.2** (`strict: true`, zero `any`) com **React 19.3.1**

**Primary Dependencies**:
- **Backend**: Spring Boot `4.1.3` (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jackson 3 `tools.jackson.*`, `RestClient`), Spring Modulith `2.1.2`, Spring AI `2.0.2` (Google Gemini Free `gemini-2.5-flash` / Ollama Local `gemma3:12b` via `AiAnalysisPort` em `shared`), Flyway `13.13.0` (`spring-boot-starter-flyway` + `flyway-database-postgresql`), motor determinístico 100% Java 25 puro `BigDecimal` (zero Ta4j em `domain`), Caffeine `3.3.1` via Spring Cache (pronto para Redis), Resilience4j `2.4.0` (`CircuitBreaker`, `TimeLimiter`, `Bulkhead`), Bucket4j `8.22.0` (`bucket4j_jdk17-core`), OWASP Java HTML Sanitizer `20261110.1`, Jakarta Bean Validation (`@Valid`)
- **Frontend**: React `19.3.1`, React Router `8.5.3`, Vite `8.4.0` (`@vitejs/plugin-react@^6.0.0`), Tailwind CSS `4.3.5` (`@tailwindcss/vite`), TanStack Table `8.21.3`, TanStack Query `5.108.4`, TradingView Lightweight Charts `5.3.0` (API v5 `addSeries` + `createPriceLine` + `createSeriesMarkers` + `ISeriesPrimitive`)

**Storage**: **PostgreSQL 18** (+ **TimescaleDB `2.31.2`** na instância compartilhada `timescale/timescaledb:2.31.2-pg18`), tabelas exclusivas prefixadas `ta_*` (`ta_daily_batch`, `ta_asset_analysis`, `ta_key_region`), migrações Flyway exclusivas no bloco **`V060`–`V069`** (`V060`–`V063` utilizadas, `V064`–`V069` com **6 slots livres**; após esgotamento do bloco primário, evoluções futuras **DEVEM** usar sub-versões Flyway **`V069_1__...`**, **`V069_2__...`** sem jamais invadir a faixa de outro módulo; `ddl-auto=validate`), precisão estrita `NUMERIC(20,8)` / `NUMERIC(10,4)`, timestamps UTC em `TIMESTAMPTZ`, cache L1 Caffeine via Spring Cache (`ta-latest-batch`, `ta-analyses-facets`, `ta-analysis-detail`, `ta-analysis-chart`)

**Testing**: JUnit 5 + AssertJ (unitários puros `BigDecimal`, padrões, estágios, `Nenhum`, fallback e guardrail não-consultivo), **Testcontainers `2.0.5`** (PostgreSQL 18 real + Flyway `V060`–`V063` + troca atômica), Spring MockMvc + Spring Security Test (headers OWASP, `@Valid`, RFC 9457, SQLi/XSS, Bucket4j `429`), `spring-modulith-starter-test` (`ApplicationModules.verify()`) + **ArchUnit `1.5.1`**, Frontend `tsc --noEmit` + **Vitest `5.1.2`** + `@testing-library/react`, Supply Chain com **OWASP Dependency-Check `13.0.0`** + **CycloneDX** + `npm audit`

**Target Platform**: Aplicação Web Responsiva (Desktop e Mobile retrato/paisagem sem rolagem horizontal) servida por backend Linux/Docker JVM 25 + SPA em navegadores modernos (Chrome, Edge, Firefox, Safari)

**Project Type**: Módulo de domínio (`com.cryptostocks.technicalanalysis` + `frontend/src/features/technical-analysis/`) dentro de Monólito Modular Web full-stack (`backend/` + `frontend/` + `infra/`)

**Performance Goals**:
- Lote diário determinístico de 250 Cripto + 200 Ações EUA concluído em `< 15 s` (meta interna `< 5 s` para o cálculo puro em memória), bem antes da abertura do pregão norte-americano (`SC-001`)
- Troca atômica de lote (`SUPERSEDED` + `PUBLISHED`) em `< 10 ms` com zero janela de tabela vazia (`SC-002`)
- Atualização de tabela com filtragem combinada de 3 colunas + busca em `p95 < 250 ms` no backend e `< 2 s` ponta a ponta (`SC-003`)
- Abertura de `Ver análise` (painel direito + `Regiões Importantes`) em `p95 < 150 ms`; comentário técnico em cache hit em `< 50 ms`; gráfico anotado em `60 FPS` (Desktop/Mobile)

**Constraints**:
- **Zero custos pagos**: reutilização total dos universos Top 250 Cripto (`002`) e Top 200 Ações EUA (`004`) sem chamadas externas duplicadas; IA apenas sob demanda em cota gratuita/local com cache diário por lote e fallback determinístico automático
- **Zero `double`/`float`**: `BigDecimal` (`MathContext(20, RoundingMode.HALF_EVEN)`) + `NUMERIC(20,8)`/`NUMERIC(10,4)` + `WRITE_BIGDECIMAL_AS_PLAIN`
- **Sem arquivo histórico navegável**: somente o lote `PUBLISHED` mais recente por aba (`Clarificação 2`)
- **Postura estritamente informativa e não-consultiva**: aviso permanente e guardrail bloqueando recomendações imperativas de compra/venda (`Princípio VI`)
- **OWASP ASVS Nível 2**: Spring Security ativo sem login na Fase 1, headers estritos, Bucket4j no endpoint de comentário IA, consultas 100% parametrizadas com allowlist de ordenação e RFC 9457 (`ProblemDetail`)

**Scale/Scope**: 450 análises diárias ativas (`250` Cripto + `200` Ações EUA), 1 página principal com 2 abas de mercado, 6 colunas padronizadas, 4 filtros combináveis (`Sentimento`, `Padrão Gráfico`, multi-seleção `Estágio do Padrão`, busca textual), modal/tela `Ver análise` em 2 painéis + overlay de tela cheia em 1 clique, 5 endpoints REST sob `/api/v1/technical-analysis/...`, 3 tabelas PostgreSQL (`ta_*`) em 4 migrações iniciais (`V060`–`V063`, bloco reservado `V060`–`V069`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Design (Antes da Fase 0)

| Gate | Princípio | Status Pré-Design | Evidência / Condição Planejada |
| --- | --- | --- | --- |
| **G1** | I — Monólito Modular & Hexagonal | **PASS** | Módulo isolado `com.cryptostocks.technicalanalysis` com `api/`, `domain/` (Java puro sem Spring/JPA/HTTP/Jackson), `application/`, `adapter/`; consome `002 radar` e `004 stocks` exclusivamente via APIs públicas (`CryptoMarketDataPort`, `UsStocksMarketDataPort`) sem FKs ou JOINs inter-módulos; verificado por `ApplicationModules.verify()` e ArchUnit. |
| **G2** | II — Precisão Financeira, Temporal & PostgreSQL/Flyway | **PASS** | Proibição absoluta de `double`/`float` (`BigDecimal` + `NUMERIC(20,8)`/`NUMERIC(10,4)`); `Instant`/`TIMESTAMPTZ` UTC com `Clock` injetável e `ZoneId` explícito (`America/Sao_Paulo` / `America/New_York`); migrações exclusivas `V060`–`V069` (`V060`–`V063` em uso, 6 slots livres, com política oficial de sub-versionamento pós-faixa `V069_1__...`, `V069_2__...` e `ddl-auto=validate`); cache L1 Caffeine via Spring Cache pronto para Redis. |
| **G3** | III — Fronteira `owner_id` & Prontidão para Login | **PASS** | As 3 tabelas `ta_*` constituem modelo global de leitura compartilhada de mercado (idêntico para todos os usuários; filtros de tabela são mantidos por sessão no frontend conforme `FR-012`), portanto não armazenam dados pessoais de carteira/usuário. Mesmo assim, o módulo opera integrado ao `OwnerContextPort` (`ScopedValue<UUID>` em `shared`) para correlação de auditoria e rate limiting por titular, mantendo prontidão total sem reescrita para Fase 2 JWT/OAuth2 + RLS caso futuras preferências persistidas de usuário sejam introduzidas. |
| **G4** | III — Hardening OWASP ASVS L2 & Segurança de I/O | **PASS** | Spring Security 7 ativo com CSP estrito, `nosniff`, `DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy`, HSTS e CORS allowlist; Actuator restrito a `health`/`info` local; zero `@Entity` em Controllers (somente `record` DTOs com `@Valid`); consultas 100% parametrizadas + allowlist enum em `ORDER BY`; sanitização OWASP HTML Sanitizer `20261110.1` na busca e saída de IA; zero chamadas HTTP diretas (SSRF controlado em `shared`); Bucket4j `8.22.0` no comentário IA; erros RFC 9457 `ProblemDetail` sem stack trace. (Upload de imagem não aplicável ao escopo de `006`). |
| **G5** | IV — Fontes 100% Gratuitas, Reuso & Degradação Graciosa | **PASS** | Lote diário 07:00 100% determinístico reutilizando OHLCV já ingerido por `002` (Top 250 Cripto 24/7) e `004` (Top 200 EUA dias úteis) com 0 chamadas externas duplicadas; publicação atômica preservando último lote válido; comentário sob demanda via `AiAnalysisPort` (Gemini Free / Ollama Local) com Resilience4j + cache diário por lote + fallback determinístico automático; endpoint `/chart` desacoplado preservando o painel direito em falha gráfica. |
| **G6** | V — Qualidade Java/Spring Boot, React/TS & OpenAPI 3.1 | **PASS** | Java 25 (`record`, `sealed interface`, injeção por construtor sem `@Autowired` em campo, `@Transactional(readOnly = true)` em leituras, zero transação aberta durante chamada IA, Controllers enxutos); Frontend React `19.3.1` + TypeScript `7.0.2` (`strict: true`) + Vite `8.4.0` + Tailwind `4.3.5` derivado de OpenAPI `3.1`, zero `dangerouslySetInnerHTML`, `AbortSignal` contra corridas de filtro, moeda padrão `USD`, responsividade Desktop/Mobile e acessibilidade (tooltips por mouse/teclado/toque + `ESC` em camadas). |
| **G7** | V — Pirâmide de Testes & Supply Chain | **PASS** | Plano inclui testes unitários de domínio (`BigDecimal`, padrões, estágios, `Nenhum`, fallback, guardrail), integração real Testcontainers PostgreSQL 18 + Flyway `V060`–`V063`, contrato REST & segurança MockMvc/Spring Security, `ApplicationModules.verify()` + ArchUnit, frontend `tsc --noEmit` + Vitest + Testing Library, OWASP Dependency-Check `13.0.0`, CycloneDX SBOM e `npm audit`. |
| **G8** | VI — Postura Estritamente Informativa & Não-Custodial | **PASS** | Aviso permanente não-consultivo em todo o módulo e em 100% das telas `Ver análise`; prompt ancorado + `NonAdvisoryGuardrail` determinístico proibindo linguagem imperativa de compra/venda ou dados inventados; escopo 100% informacional e não-custodial sem chaves de corretoras. |

### Reavaliação Pós-Design (Após Fase 1: `research.md`, `data-model.md`, `contracts/`, `quickstart.md`)

| Gate | Status Pós-Design | Verificação Concreta nos Artefatos de Fase 1 |
| --- | --- | --- |
| **G1** | **PASS** | [modulith-api.md](./contracts/modulith-api.md) formaliza explicitamente `@ApplicationModule(displayName = "Technical Analysis", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`, `@NamedInterface("api")` em `com.cryptostocks.technicalanalysis.api`, as assinaturas canônicas de `CryptoMarketDataPort` (`002`), `UsStocksMarketDataPort` (`004`) e `shared` (`OwnerContextPort`, `AiAnalysisPort`, `TextSanitizerPort`, `Clock`) atrás de adaptadores em `adapter/out/modulith` e `adapter/out/ai`, além de regras ArchUnit explícitas impedindo vazamento de Spring/JPA/HTTP no `domain` e proibindo clientes HTTP diretos em `006`. |
| **G2** | **PASS** | [data-model.md](./data-model.md) define `V060`–`V063` (bloco `V060`–`V069`, 6 slots livres + política oficial de sub-versionamento `V069_1__...`, `V069_2__...` pós-faixa), `NUMERIC(20,8)`/`NUMERIC(10,4)`, `TIMESTAMPTZ` UTC, índices únicos parciais para troca atômica `PROCESSING → PUBLISHED → SUPERSEDED`, constraint `chk_ta_pattern_consistency` para `Nenhum` e estratégia Caffeine Redis-ready; [openapi.yaml](./contracts/openapi.yaml) serializa todos os decimais via `DecimalString` (`type: string`, `format: decimal`, `pattern: '^-?\d+(\.\d+)?$'`) sem float binário. |
| **G3** | **PASS** | Confirmado em [data-model.md](./data-model.md) que `ta_*` é estritamente leitura global de mercado sem entidades pessoais; [modulith-api.md](./contracts/modulith-api.md) integra `OwnerContextPort` (`ScopedValue<UUID>`) para auditoria e rate limiting, [openapi.yaml](./contracts/openapi.yaml) declara `security: []` (Fase 1 aberta) + `components.securitySchemes.bearerAuth` (prontidão JWT/OAuth2 Fase 2), e `V063` aplica privilégios mínimos DML ao papel `app_user` (`NOBYPASSRLS`). |
| **G4** | **PASS** | [openapi.yaml](./contracts/openapi.yaml) especifica enums fechados, regex estrita em `query`, enum allowlist `AnalysisSortField`, cabeçalhos OWASP (`nosniff`, `DENY`, `no-referrer`), RFC 9457 `ProblemDetail` canônico de 9 propriedades (`type`, `title`, `status`, `detail`, `instance`, `code`, `timestamp`, `traceId`, `violations` com `rejectedValue`, `additionalProperties: true`; `400`/`404`/`422`/`429`/`503`) e `Retry-After` para Bucket4j no `POST .../commentary`; [research.md](./research.md) detalha sanitização OWASP e zero concatenação SQL. |
| **G5** | **PASS** | [research.md](./research.md) e [modulith-api.md](./contracts/modulith-api.md) comprovam 0 chamadas externas de mercado às 07:00 BRT, calendário NYSE/Nasdaq + validação `source_ohlcv_close_date` para evitar sobrescrita sem pregão, fallback determinístico automático em `POST .../commentary` e desacoplamento total de `GET .../chart` (`FR-016`). |
| **G6** | **PASS** | [openapi.yaml](./contracts/openapi.yaml) entrega contrato OpenAPI `3.1.0` completo para geração de tipos TS; [research.md](./research.md) exige API v5 do Lightweight Charts `5.3.0` (`addSeries`), `ESC` em fase de captura e execução da IA estritamente fora de `@Transactional`. |
| **G7** | **PASS** | [quickstart.md](./quickstart.md) define cenários executáveis cobrindo `US1`–`US3`, Edge Cases, Testcontainers PG18, MockMvc/Segurança, `ApplicationModules.verify()`, ArchUnit, `tsc --noEmit`, Vitest, OWASP Dependency-Check e CycloneDX SBOM. |
| **G8** | **PASS** | `nonAdvisoryDisclaimer` é campo `required` em todos os payloads principais de [openapi.yaml](./contracts/openapi.yaml), e `NonAdvisoryGuardrail` + `DeterministicCommentaryGenerator` em [research.md](./research.md) garantem 0 recomendações imperativas e 0 valores inventados. |

**Veredito dos Portões**: **8/8 PASS (Pré-Design e Pós-Design)** — nenhuma violação constitucional detectada.

## Project Structure

### Documentation (this feature)

```text
specs/006-analise-tecnica-auto/
├── plan.md                      # Este plano de implementação (/speckit-plan)
├── research.md                  # Fase 0: decisões determinísticas, publicação atômica, IA/fallback e UX tela cheia
├── data-model.md                # Fase 1: tabelas ta_*, Flyway V060–V069, estados atômicos, JSONB e cache
├── quickstart.md                # Fase 1: guia executável de validação funcional, segurança e testes
├── contracts/
│   ├── openapi.yaml             # Fase 1: contrato OpenAPI 3.1 (/api/v1/technical-analysis/...)
│   └── modulith-api.md          # Fase 1: portas Spring Modulith consumidas (002/004/shared) e expostas
└── tasks.md                     # Fase 2 (/speckit-tasks — NÃO criado pelo /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── pom.xml                                                                  # Monólito Modular Maven (Java 25, Spring Boot 4.1.3, Modulith 2.1.2, Spring AI 2.0.2)
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/technicalanalysis/
    │   │   ├── package-info.java                                            # @ApplicationModule(displayName = "Technical Analysis", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})
    │   │   ├── api/                                                         # Contrato público mínimo do módulo
    │   │   │   ├── package-info.java                                        # @NamedInterface("api")
    │   │   │   ├── TechnicalAnalysisMarket.java                             # Enum CRYPTO | US_STOCKS (sem colisão com shared.domain.MarketType)
    │   │   │   ├── TechnicalAnalysisBatchSummaryPort.java
    │   │   │   ├── PublishedBatchSummary.java                               # record imutável
    │   │   │   └── TechnicalAnalysisBatchPublishedEvent.java                # Evento Spring Modulith (Outbox)
    │   │   ├── domain/                                                      # Java 25 PURO (ZERO Spring/JPA/HTTP/Jackson/double/float)
    │   │   │   ├── model/
    │   │   │   │   ├── BatchStatus.java                                     # PROCESSING, PUBLISHED, SUPERSEDED, FAILED
    │   │   │   │   ├── DailyBatch.java
    │   │   │   │   ├── AssetAnalysis.java
    │   │   │   │   ├── Sentiment.java                                       # BULLISH, NEUTRO, BEARISH
    │   │   │   │   ├── ChartPatternCode.java                                # NENHUM + padrões clássicos fechados
    │   │   │   │   ├── PatternStage.java                                    # EMERGENTE, ROMPIMENTO, RETESTE, HISTORICO
    │   │   │   │   ├── KeyRegion.java
    │   │   │   │   ├── KeyRegionType.java                                   # SUPORTE, RESISTENCIA
    │   │   │   │   ├── ChartGeometry.java                                   # record / sealed estruturas geométricas BigDecimal
    │   │   │   │   ├── CommentarySource.java                                # AI_GEMINI, AI_OLLAMA, DETERMINISTIC_FALLBACK
    │   │   │   │   └── OhlcvBar.java                                        # record BigDecimal imutável
    │   │   │   └── service/
    │   │   │       ├── SmaSentimentCalculator.java                          # SMA 20/50 + rationale determinístico PT-BR
    │   │   │       ├── SwingPivotDetector.java                              # Fractais N=5 em BigDecimal
    │   │   │       ├── KeyRegionExtractor.java                              # Clusters ±1.5% + role reversal
    │   │   │       ├── ChartPatternDetector.java                            # Regressão BigDecimal + catálogo clássico + Nenhum
    │   │   │       ├── PatternStageClassifier.java                          # Emergente/Rompimento/Reteste/Histórico + rationale
    │   │   │       ├── TechnicalAnalysisBatchEngine.java                    # Orquestrador puro de análise por ativo
    │   │   │       ├── DeterministicCommentaryGenerator.java                # Fallback estruturado PT-BR 100% factual
    │   │   │       └── NonAdvisoryGuardrail.java                            # Filtro determinístico anti-prescritivo
    │   │   ├── application/
    │   │   │   ├── port/
    │   │   │   │   ├── in/
    │   │   │   │   │   ├── GetLatestBatchUseCase.java
    │   │   │   │   │   ├── QueryAnalysesUseCase.java
    │   │   │   │   │   ├── GetAnalysisDetailUseCase.java
    │   │   │   │   │   ├── GetAnalysisChartUseCase.java
    │   │   │   │   │   ├── GenerateOrGetCommentaryUseCase.java
    │   │   │   │   │   └── RunDailyBatchUseCase.java
    │   │   │   │   └── out/
    │   │   │   │       ├── TechnicalAnalysisBatchRepositoryPort.java
    │   │   │   │       ├── AssetAnalysisRepositoryPort.java
    │   │   │   │       ├── MarketOhlcvProviderPort.java
    │   │   │   │       ├── UsMarketCalendarPort.java
    │   │   │   │       └── TechnicalCommentaryAiPort.java
    │   │   │   └── service/
    │   │   │       ├── TechnicalAnalysisQueryService.java                   # @Transactional(readOnly = true) + Spring Cache
    │   │   │       ├── TechnicalCommentaryService.java                      # Cache check -> AI fora de tx -> Guardrail -> Save tx
    │   │   │       └── DailyBatchGenerationService.java                     # Lock + cálculo + troca atômica + evict afterCommit
    │   │   └── adapter/
    │   │       ├── in/
    │   │       │   ├── web/
    │   │       │   │   ├── TechnicalAnalysisController.java                 # /api/v1/technical-analysis/** (enxuto, @Valid)
    │   │       │   │   ├── AnalysisSortField.java                           # Enum allowlist ORDER BY
    │   │       │   │   └── dto/                                             # Java record DTOs alinhados ao openapi.yaml
    │   │       │   └── scheduler/
    │   │       │       └── DailyTechnicalAnalysisScheduler.java             # 07:00 BRT + janela de recuperação 07:30/08:00 BRT
    │   │       └── out/
    │   │           ├── persistence/
    │   │           │   ├── TaDailyBatchJpaEntity.java
    │   │           │   ├── TaAssetAnalysisJpaEntity.java
    │   │           │   ├── TaKeyRegionJpaEntity.java
    │   │           │   ├── TaDailyBatchSpringRepository.java
    │   │           │   ├── TaAssetAnalysisSpringRepository.java
    │   │           │   ├── TaPersistenceAdapter.java
    │   │           │   └── TaPersistenceMapper.java
    │   │           ├── ai/
    │   │           │   └── SpringAiCommentaryAdapter.java                   # Delega para shared.port.AiAnalysisPort + Resilience4j
    │   │           └── modulith/
    │   │               ├── RadarCryptoMarketDataAdapter.java                # Anti-corruption sobre radar.api.CryptoMarketDataPort
    │   │               └── StocksUsMarketDataAdapter.java                   # Anti-corruption sobre stocks.api.UsStocksMarketDataPort
    │   └── resources/db/migration/
    │       ├── V060__ta_create_daily_batch.sql
    │       ├── V061__ta_create_asset_analysis.sql
    │       ├── V062__ta_create_key_region.sql
    │       └── V063__ta_grants_and_retention_indexes.sql
    └── test/java/com/cryptostocks/technicalanalysis/
        ├── domain/                                                          # Unitários puros: SMA, padrões, estágios, S/R, Nenhum, guardrail, fallback
        ├── application/                                                     # Testes de orquestração do lote, calendário EUA e cache de comentário
        ├── adapter/in/web/                                                  # MockMvc: contrato OpenAPI, headers OWASP, RFC 9457, SQLi/XSS, Bucket4j 429
        └── integration/                                                     # Testcontainers PG18 + Flyway V060–V063 + atomic swap + filtros AND/OR

frontend/
└── src/features/technical-analysis/
    ├── api/
    │   ├── technicalAnalysisApi.ts                                          # Cliente tipado derivado de contracts/openapi.yaml
    │   └── technicalAnalysisQueries.ts                                      # Hooks TanStack Query 5 (AbortSignal + query isolada de /chart)
    ├── types/
    │   └── technicalAnalysis.types.ts                                       # Tipos estritos sincronizados com OpenAPI 3.1
    ├── state/
    │   └── useTaFilterStore.ts                                              # Filtros independentes por aba (CRYPTO | US_STOCKS) em sessão
    ├── utils/
    │   └── formatUsdPrice.ts                                                # Formatação adaptativa USD (2 casas >= $1; até 8 casas < $1)
    ├── components/
    │   ├── TechnicalAnalysisPage.tsx                                        # Abas Cripto / Ações EUA, badge do lote ativo e aviso não-consultivo
    │   ├── TaFilterBar.tsx                                                  # Sentimento, Padrão, multi-Estágio OR, busca, chips, contagem e Limpar filtros
    │   ├── TaAnalysesTable.tsx                                              # TanStack Table 8.21 — exatamente 6 colunas + estado vazio
    │   ├── TaTooltipBadge.tsx                                               # Tooltip acessível (hover + teclado + toque) e tratamento seguro de Nenhum
    │   ├── AnalysisDetailModal.tsx                                          # Layout 2 painéis (Ver análise) + ErrorBoundary no painel esquerdo
    │   ├── AnnotatedTechnicalChart.tsx                                      # Lightweight Charts 5.3 (addSeries + PriceLine + PatternGeometryPrimitive)
    │   ├── PatternGeometryPrimitive.ts                                      # ISeriesPrimitive Canvas 2D para canais, fundos/topos duplos e triângulos
    │   ├── FullscreenChartOverlay.tsx                                       # Tela cheia 1-clique com captura ESC em camadas preservando Ver análise
    │   ├── KeyRegionsPanel.tsx                                              # Painel Regiões Importantes (Suporte/Resistência com cor + rótulo)
    │   └── TechnicalCommentaryCard.tsx                                      # Trigger POST .../commentary, indicador de origem e degradação graciosa
    └── __tests__/                                                           # Vitest + Testing Library (filtros AND/OR, abas, ESC em camadas, falha de /chart)
```

**Structure Decision**: Adotada a estrutura canônica de monólito modular web (`backend/` + `frontend/` + `infra/`) definida na Constituição (`Princípio I`) e em `shared-tech-research.md`, alocando o módulo `com.cryptostocks.technicalanalysis` com segregação hexagonal estrita (`api/`, `domain/`, `application/`, `adapter/`), bloco Flyway exclusivo `V060`–`V069` (`ta_*`, com `V060`–`V063` utilizadas e 6 slots livres; política oficial de evolução pós-faixa exigindo sub-versões `V069_1__...`, `V069_2__...` sem jamais invadir a faixa de outro módulo), namespace REST exclusivo `/api/v1/technical-analysis/...` e feature frontend isolada em `frontend/src/features/technical-analysis/`. O pacote `adapter/out/marketdata` foi intencionalmente substituído por `adapter/out/modulith` para tornar explícito na estrutura física que `006` não faz chamadas HTTP externas de mercado e reutiliza 100% dos dados locais via portas públicas de `002 radar` e `004 stocks`.

## Complexity Tracking

Nenhuma violação constitucional ou desvio técnico foi introduzido neste plano (`G1`–`G8` aprovados integralmente em Pré-Design e Pós-Design); portanto, não há exceções a justificar.
