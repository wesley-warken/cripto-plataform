# Implementation Plan: Portfólio de Criptomoedas e Ações Americanas (Stocks)

**Branch**: `001-portfolio-cripto-stocks` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-portfolio-cripto-stocks/spec.md`

## Summary

Implementar o módulo **`portfolio`** (`com.cryptostocks.portfolio`, Feature 001) dentro do Monólito Modular Spring Modulith + SPA React/TypeScript, entregando gestão patrimonial manual ilimitada e não-custodial com ambientes estritamente segregados entre **Criptomoedas** e **Ações Americanas (Stocks)**, acesso direto sem tela de login na Fase 1 (com `owner_id` + PostgreSQL `FORCE ROW LEVEL SECURITY` prontos para autenticação futura), motor contábil determinístico em `BigDecimal` (dedução automática de taxa e **Custo Médio Proporcional** em retiradas, incluindo retirada direta de `Sem Carteira`, consulta de `Posições Encerradas` e proteção contra duplicidade de mutações financeiras via `Idempotency-Key` + `pf_idempotency_record`), atualização automática em ciclo fixo de **60 segundos** sobre caches compartilhados de fontes 100% gratuitas, conversão multimoeda (`USD`/`BRL`/`EUR`), multi-carteiras com exclusão não-destrutiva, privacidade visual em duas camadas aplicada no backend, anotações independentes por ativo e por lote, favoritos unificados com o `radar` (`002`), gráficos de alocação (100%) e rentabilidade histórica (`Semanal`/`Mensal`/`Anual` + filtro por ativo + modo expandido) e painel informativo de sentimento cripto com omissão graciosa de baixa capitalização (rank 2000–3000+).

## Technical Context

**Language/Version**: Java 25 LTS (Eclipse Temurin `25.x`, Virtual Threads e `ScopedValue`) no backend; TypeScript `7.0.2` (`strict: true`, zero `any`) com React `19.3.1` no frontend.

**Primary Dependencies**:
- Backend: Spring Boot `4.1.3` (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jackson 3 `tools.jackson.*` com `WRITE_BIGDECIMAL_AS_PLAIN`, `RestClient`), Spring Modulith `2.1.2`, Flyway `13.13.0` (`spring-boot-starter-flyway` + `flyway-database-postgresql`), Caffeine `3.3.1` (Spring Cache, Redis-ready), Resilience4j `2.4.0`, Bucket4j `8.22.0` (`bucket4j_jdk17-core`), OWASP Java HTML Sanitizer `20261110.1`.
- Frontend: React `19.3.1`, TypeScript `7.0.2`, Vite `8.4.0`, Tailwind CSS `4.3.5` (`@tailwindcss/vite`), React Router `8.5.3`, TanStack Query `5.108.4`, TanStack Table `8.21.3`, TradingView Lightweight Charts `5.3.0` (API v5 `addSeries(LineSeries, ...)`), `lucide-react` `1.82.0`, fontes self-hosted `@fontsource-variable/{plus-jakarta-sans,jetbrains-mono}` `5.3.0`, movimento CSS `transitions.dev` (`transitions-dev@0.3.0`) e componentes `reactbits.dev` (`TS-TW` + `motion` `14.14.0`) conforme `DESIGN.md`.

**Storage**: PostgreSQL 18 + TimescaleDB `2.31.2` (`timescale/timescaledb:2.31.2-pg18`), migrações exclusivas Flyway `V010`–`V017` (`V018`–`V019` reservados; política oficial pós-faixa: esgotado o bloco primário `V010`–`V019`, evoluções futuras DEVEM usar sub-versões Flyway `V019_1__...`, `V019_2__...` e jamais invadir a faixa de outro módulo), **7 tabelas prefixadas `pf_*`** (`pf_wallets`, `pf_contributions`, `pf_withdrawals`, `pf_asset_settings`, `pf_view_preferences`, hipertabela `pf_profitability_snapshots`, `pf_idempotency_record`), favoritos unificados delegados a `sh_user_favorites` (`V006` via `com.cryptostocks.shared.port.FavoritePort`), precisão `NUMERIC(20,8)`/`NUMERIC(28,8)`, timestamps `TIMESTAMPTZ` UTC, `ddl-auto=validate`, `open-in-view=false`, `owner_id UUID NOT NULL` + `FORCE ROW LEVEL SECURITY` sob role não-superuser `app_user`.

**Testing**: JUnit 5 + AssertJ (unitários puros de `BigDecimal` e Custo Médio Proporcional), Testcontainers `2.0.5` (`timescale/timescaledb:2.31.2-pg18` + Flyway `V010`–`V017` + testes reais de RLS e idempotência), MockMvc + Spring Security Test (headers OWASP, `@Valid`, `Idempotency-Key` replay/conflito, RFC 9457 `ProblemDetail`, XSS, SQLi, Bucket4j `429`), `spring-modulith-starter-test` (`ApplicationModules.verify()`) + ArchUnit `1.5.1`, Vitest `5.1.2` + `@testing-library/react` + `tsc --noEmit`, OWASP Dependency-Check `13.0.0` + CycloneDX SBOM + `npm audit`.

**Target Platform**: Servidor Linux containerizado (Docker / JVM 25 LTS) + navegadores web modernos Desktop e Mobile (retrato/paisagem responsivos com acessibilidade de teclado).

**Project Type**: Módulo de domínio (`portfolio`) em aplicação Web Monólito Modular (backend REST + SPA frontend).

**Performance Goals**:
- Resposta `p95 < 200ms` para `GET /api/v1/portfolio/overview`, `GET /api/v1/portfolio/allocation`, `GET /api/v1/portfolio/wallets` e `GET /api/v1/portfolio/favorites` a partir de cache L1 Caffeine de cotações (60s) e índices compostos por `owner_id`.
- Interações de filtro multi-carteiras, troca de moeda (`USD`/`BRL`/`EUR`), acionamento do olho mestre e alternância de período/modo expandido refletindo na UI em `< 2s` (`SC-005`).
- Zero chamadas HTTP externas disparadas por clique do usuário no ciclo de 60s (consumo exclusivo de caches compartilhados de `shared`/`radar`/`stocks`).

**Constraints**:
- Proibição absoluta de `double`/`float` em cálculos financeiros e de `DOUBLE PRECISION`/`REAL` no PostgreSQL (Princípio II — NON-NEGOTIABLE).
- Acesso aberto sem tela de login na Fase 1, porém 100% endurecido segundo OWASP ASVS Nível 2 e estruturado com `owner_id` + RLS para login futuro sem migração destrutiva (Princípio III — NON-NEGOTIABLE).
- Idempotência obrigatória via cabeçalho `Idempotency-Key` (UUID) em `POST /api/v1/portfolio/contributions`, `POST /api/v1/portfolio/withdrawals` e `POST /api/v1/portfolio/wallets`, suportada por `pf_idempotency_record` (`V017__portfolio_idempotency.sql`) com replay exato e conflito `409 Conflict` (`IDEMPOTENCY_CONFLICT`) em divergência de hash SHA-256.
- Fontes de mercado e câmbio 100% gratuitas (`Binance Public`, `CoinGecko Demo`, `Yahoo Finance batch`, `Finnhub Free`, `AwesomeAPI`, `Frankfurter`, `Alternative.me`) sem chamadas duplicadas entre módulos (Princípio IV).
- Postura 100% informativa e não-custodial: zero recomendações de compra/venda, zero armazenamento de API keys de corretora e sincronização automática de DCA explicitamente fora de escopo (Princípio VI — NON-NEGOTIABLE).

**Scale/Scope**: Capacidade ilimitada de ativos distintos, lotes de aporte, retiradas e carteiras em `CRYPTO` e `US_STOCK` na instância única persistida (preparada para escalonamento multiusuário na Fase 2 com Redis L2 e autenticação OAuth2/JWT); cobre integralmente `FR-001`–`FR-025`, 4 User Stories (`P1`–`P2`), 12 Edge Cases e 8 Success Criteria (`SC-001`–`SC-008`).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Gate | Princípio | Avaliação Pré-Design (Antes da Fase 0) | Avaliação Pós-Design (Após Fase 1) | Status |
|---|---|---|---|---|
| **G1 — Fronteiras Modulares e Pureza Hexagonal** | Princípio I | Módulo exclusivo `com.cryptostocks.portfolio` com segregação `api/`, `domain/`, `application/`, `adapter/`; zero `JOIN`/FK cross-module; colaboração apenas por portas públicas e eventos Spring Modulith. | Confirmado em `data-model.md` (zero FKs para `sh_*`/`rd_*`/`st_*`), `contracts/modulith-api.md` (`@ApplicationModule(displayName = "Portfolio", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`, consumidor estritamente acíclico sem dependência em `platform` e sem dependência reversa; consumo exclusivo das portas/eventos canônicos `OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `AssetDirectoryPort`, `TextSanitizerPort`, `CryptoMarketDataPort`, `RadarSnapshotQueryPort`, `RadarCycleCompletedEvent`, `StocksQuotePort`, `UsStocksMarketDataPort`, `UsStocksQuotesRefreshedEvent`) e suíte `ApplicationModules.verify()` + ArchUnit `1.5.1`. | **PASS** |
| **G2 — Precisão Financeira, Temporal e Modelagem PG/Flyway** | Princípio II | Proibição absoluta de `double`/`float`; adoção de `BigDecimal` (`HALF_EVEN`), `NUMERIC(20,8)`/`NUMERIC(28,8)`, `TIMESTAMPTZ` UTC, `DATE` civil, Flyway exclusivo `V010`–`V019`, Caffeine via Spring Cache. | Confirmado em `research.md` (§2) e `data-model.md` (§3, §6): replay determinístico em `BigDecimal`, dedução de taxa e Custo Médio Proporcional sem perda de precisão, invariante `Saldo Atual = Total de Aportes + Lucro/Prejuízo`, scripts `V010`–`V017` (`V018`–`V019` reservados; política pós-faixa por sub-versões `V019_1__...`, `V019_2__...`), hipertabela `pf_profitability_snapshots` e controle de idempotência `pf_idempotency_record` (`V017`). | **PASS** |
| **G3 — Titularidade (`owner_id`) e Prontidão para Login** | Princípio III | Todas as tabelas `pf_*` exigem `owner_id UUID NOT NULL` indexado, resolvido via `OwnerContextPort` (`ScopedValue`), com acesso aberto na Fase 1 e prontidão para JWT/OAuth2 + RLS na Fase 2. | Confirmado em `data-model.md` (§1, §3, `V016`, `V017`) e `research.md` (§8): 100% das 7 tabelas `pf_*` (mais `sh_user_favorites` em `V006`) possuem `owner_id` default da instância + `FORCE ROW LEVEL SECURITY` para `app_user` + `RlsJpaTransactionManager` (`set_config` local) + `open-in-view=false`; OpenAPI 3.1 declara `security: []` e `components.securitySchemes.bearerAuth` (JWT Fase 2). | **PASS** |
| **G4 — Hardening OWASP ASVS, Zero JPA na API e Segurança de I/O** | Princípio III | Spring Security 7 ativo, headers estritos (CSP, `nosniff`, `DENY`, `no-referrer`, `Permissions-Policy`, HSTS), CORS allowlist, Actuator restrito, DTOs `record` `@Valid`, OWASP HTML Sanitizer, allowlist `ORDER BY`, Bucket4j e RFC 9457. | Confirmado em `contracts/openapi.yaml` (`ProblemDetail` RFC 9457 canônico de 9 campos + `additionalProperties: true`, `Idempotency-Key` obrigatório em mutações financeiras, enum `sort` allowlist, paginação `page`/`size`/`sort`, limites de tamanho e `429` Bucket4j), `research.md` (§8) e `quickstart.md` (Cenários V5 e V6). Nota: upload de imagem não se aplica ao módulo `001` (exclusivo do `Deep Chart` em `007`). | **PASS** |
| **G5 — Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa** | Princípio IV | Consumo exclusivo de caches compartilhados (`shared`/`radar`/`stocks`) em fontes gratuitas (Binance, CoinGecko Demo, Yahoo batch, Finnhub Free, AwesomeAPI, Frankfurter, Alternative.me) com Resilience4j e *stale-while-revalidate*. | Confirmado em `research.md` (§3, §7) e `contracts/modulith-api.md` (§3): zero polling externo duplicado em `portfolio`; ciclo fixo 60s lendo cache L1 compartilhado; preservação de últimas cotações/câmbio com `stale: true` e `asOf` explícito; omissão graciosa de sentimento low-cap. | **PASS** |
| **G6 — Engenharia Java/Spring Boot, Frontend React/TS e OpenAPI 3.1** | Princípio V | Java 25 (`record`, `sealed interface`, injeção por construtor, `@Transactional(readOnly = true)` em leituras, controllers enxutos); React 19.3 + TS 7 `strict` + Vite 8.4 + Tailwind 4.3 sem `dangerouslySetInnerHTML`, moeda padrão `USD`, responsivo. | Confirmado em `contracts/openapi.yaml` (OpenAPI 3.1 completo com `servers: http://localhost:8080` e rotas integrais `/api/v1/portfolio/...`, gerando tipos TS estritos), `research.md` (§1, §4) e estrutura de pacotes abaixo (controllers delegam 100% a `port.in`, Lightweight Charts v5 com `ESC` em modo expandido e acessibilidade). | **PASS** |
| **G7 — Pirâmide de Testes e Supply Chain** | Princípio V | Cobertura planejada nos 5 níveis (unitários domínio, Testcontainers PG18+Flyway+RLS, MockMvc segurança/contrato, Modulith+ArchUnit, `tsc`+Vitest) + OWASP Dependency-Check + SBOM CycloneDX + `npm audit`. | Confirmado em `quickstart.md` (§3 e §4) com comandos executáveis e critérios objetivos para todos os níveis da pirâmide, idempotência e verificação SCA/SBOM. | **PASS** |
| **G8 — Postura Estritamente Informativa e Não-Custodial** | Princípio VI | Aviso não-consultivo obrigatório em telas/respostas analíticas, zero linguagem imperativa de compra/venda, postura 100% não-custodial, sem chaves de corretora e sem DCA automático. | Confirmado em `contracts/openapi.yaml` (campo obrigatório `disclaimer` em `/api/v1/portfolio/overview`, `/api/v1/portfolio/profitability` e `/api/v1/portfolio/sentiment`), `data-model.md` (zero entidades/colunas de credencial de corretora ou DCA) e `research.md` (§7, §8). | **PASS** |

**Resultado dos Portões**: **8/8 PASS** (pré-design e pós-design), sem nenhuma violação ou exceção pendente.

## Flyway Post-Range Evolution Policy

O módulo `portfolio` (`001`) detém a faixa primária exclusiva **`V010`–`V019`** (`V010`–`V017` alocados; `V018`–`V019` reservados para evoluções incrementais). **Política oficial de evolução pós-faixa**: uma vez esgotado o bloco primário `V010`–`V019`, todas as migrações futuras do módulo `portfolio` **DEVEM** utilizar sub-versões Flyway (`V019_1__<descricao>.sql`, `V019_2__<descricao>.sql`, ...) e **JAMAIS** cruzar para a faixa de outro módulo (ex.: `V020`+ reservado ao módulo `002 radar`).

## Project Structure

### Documentation (this feature)

```text
specs/001-portfolio-cripto-stocks/
├── plan.md                      # Este arquivo (/speckit-plan)
├── research.md                  # Decisões técnicas Phase 0
├── data-model.md                # Modelo relacional pf_*, TimescaleDB, RLS, Idempotência e Flyway V010..V019 (sub-versões V019_1+ pós-faixa)
├── quickstart.md                # Cenários executáveis de validação ponta a ponta, idempotência e segurança
├── contracts/
│   ├── openapi.yaml             # Contrato REST OpenAPI 3.1 (servers: http://localhost:8080; paths /api/v1/portfolio/**)
│   └── modulith-api.md          # Contratos públicos e eventos Spring Modulith
└── tasks.md                     # Saída futura do comando /speckit-tasks (não criado nesta fase)
```

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/cryptostocks/portfolio/
    │   │   ├── package-info.java                       # @ApplicationModule(displayName = "Portfolio", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})
    │   │   ├── api/                                    # @NamedInterface("api") — eventos de observabilidade sem dependência reversa
    │   │   │   ├── package-info.java                   # @NamedInterface("api")
    │   │   │   └── PortfolioOperationRecordedEvent.java
    │   │   ├── domain/                                 # Java puro (ZERO Spring/JPA/Jackson/HTTP)
    │   │   │   ├── model/                              # AssetClass, Wallet, ContributionLot, WithdrawalRecord, AssetSettings, ViewPreferences, ConsolidatedPosition, ClosedPosition, PortfolioHeader, AllocationSlice, ProfitabilitySeries, LedgerEntry (sealed)
    │   │   │   ├── service/                            # PositionCalculator, AllocationCalculator, ProfitabilityCalculator, PrivacyProjectionService
    │   │   │   └── exception/                          # DomainException (sealed), InsufficientBalanceException, NegativeNetBalanceException, DuplicateWalletNameException, IdempotencyConflictException, InvalidFinancialInputException
    │   │   ├── application/
    │   │   │   ├── port/in/                            # Casos de uso (Overview, Contributions, Withdrawals, Wallets, Privacy, Notes, Favorites, Analytics, Preferences)
    │   │   │   ├── port/out/                           # Repositórios internos pf_* (incl. PortfolioIdempotencyRepository) e gateways hexagonais internos (PortfolioMarketQuoteGateway, PortfolioHistoricalCloseGateway, PortfolioTrendSentimentGateway, PortfolioAssetSearchGateway)
    │   │   │   └── service/                            # Implementações @Transactional / @Transactional(readOnly = true) + IdempotencyGuardService; consome portas abertas de shared (OwnerContextPort, FavoritePort, CurrencyPreferencePort, FxRatePort, AssetDirectoryPort, TextSanitizerPort)
    │   │   └── adapter/
    │   │       ├── in/
    │   │       │   ├── web/                            # Controllers REST enxutos (/api/v1/portfolio/**) + DTOs record (@Valid) + SortAllowlist + suporte a Idempotency-Key
    │   │       │   ├── scheduler/                      # Snapshot diário de rentabilidade, expurgo TTL de pf_idempotency_record e PortfolioQuoteCacheWarmer (60s via radar/stocks)
    │   │       │   └── event/                          # @ApplicationModuleListener (FavoriteToggledEvent, PreferencesUpdatedEvent, RadarCycleCompletedEvent, RadarMacroUpdatedEvent, UsStocksQuotesRefreshedEvent)
    │   │       └── out/
    │   │           ├── persistence/                    # Entidades JPA pf_* (7 tabelas, separadas do domínio), Spring Data repos e mappers
    │   │           └── marketdata/                     # Adaptadores delegando exclusivamente a radar :: api (CryptoMarketDataPort, RadarSnapshotQueryPort) e stocks :: api (StocksQuotePort, UsStocksMarketDataPort) com mapeamento AssetClass <-> MarketType
    │   └── resources/db/migration/                     # Migrações Flyway exclusivas da Feature 001 (V010–V017; V018–V019 reservados; pós-faixa: V019_1__, V019_2__...)
    │       ├── V010__portfolio_create_wallets.sql
    │       ├── V011__portfolio_create_contributions.sql
    │       ├── V012__portfolio_create_withdrawals.sql
    │       ├── V013__portfolio_create_asset_settings.sql
    │       ├── V014__portfolio_create_view_preferences.sql
    │       ├── V015__portfolio_create_profitability_snapshots.sql
    │       ├── V016__portfolio_enable_rls_and_app_grants.sql
    │       └── V017__portfolio_idempotency.sql
    └── test/java/com/cryptostocks/
        ├── ArchitectureModularityTest.java             # ApplicationModules.verify() + regras ArchUnit 1.5.1
        └── portfolio/
            ├── domain/                                 # Testes unitários BigDecimal, Custo Médio Proporcional, Privacidade e Alocação 100%
            ├── application/                            # Testes de casos de uso, exclusão não-destrutiva de carteiras e guarda de idempotência SHA-256
            ├── adapter/in/web/                         # Testes MockMvc: contrato OpenAPI, Idempotency-Key (replay 200/201 + conflito 409), headers OWASP, XSS, SQLi, Bucket4j 429, RFC 9457
            └── adapter/out/persistence/                # Testes Testcontainers 2.0.5 PG18+TimescaleDB: Flyway V010..V017, NUMERIC, UTC e RLS app_user (7 tabelas pf_*)

frontend/
└── src/features/portfolio/
    ├── api/                                            # Cliente tipado derivado de contracts/openapi.yaml + gerador UUID Idempotency-Key + hooks TanStack Query (60s refresh)
    ├── types/                                          # Tipos TypeScript strict (espelho OpenAPI 3.1)
    ├── pages/
    │   └── PortfolioPage.tsx                           # Orquestração da tela Portfólio, alternador Cripto/Stocks e modo expandido
    ├── components/
    │   ├── AutoRefreshCountdownBar.tsx                 # Barra fixa 60s sincronizada ao TanStack Query + badge stale
    │   ├── PortfolioHeaderKpis.tsx                     # Total de Aportes, Saldo Atual, Lucro/Prejuízo, moeda e olho mestre
    │   ├── AssetClassSwitcher.tsx                      # Seletor Cripto vs Ações Americanas (Stocks)
    │   ├── WalletFilterModal.tsx                       # Filtro multi-carteiras + gestão e exclusão não-destrutiva
    │   ├── OverviewTable.tsx                           # Panorama Geral (TanStack Table) + toggle Posições Encerradas + olho/nota por ativo
    │   ├── AssetLedgerDrawer.tsx                       # Detalhamento dos Aportes (edição, nota por lote, exclusão, retiradas)
    │   ├── ContributionFormModal.tsx                   # Cadastro/edição manual de aporte com cotação pré-preenchida e taxa
    │   ├── WithdrawalFormModal.tsx                     # Cadastro de retirada restrito a ativos detidos + suporte a Sem Carteira
    │   ├── FavoritesPanel.tsx                          # Painel de favoritos segregado por classe
    │   ├── AllocationChart.tsx                         # Gráfico SVG acessível de distribuição/alocação (100%)
    │   ├── ProfitabilityChart.tsx                      # Lightweight Charts 5.3 (Semanal/Mensal/Anual, filtro ativo, modo expandido + ESC)
    │   └── CryptoSentimentPanel.tsx                    # Painel informativo de sentimento (omissão graciosa low-cap + disclaimer)
    └── __tests__/                                      # Testes Vitest + Testing Library (moeda, privacidade, filtros, estados vazios)
```

**Structure Decision**: Adota-se a estrutura de Monólito Modular (`backend/src/main/java/com/cryptostocks/portfolio` + `frontend/src/features/portfolio`) definida na Constituição e no blueprint compartilhado. A segregação rigorosa em `api/`, `domain/`, `application/` e `adapter/` isola integralmente a matemática financeira (`BigDecimal`) de detalhes de persistência/HTTP e permite extração futura de `portfolio` em microsserviço independente sem reescrita do domínio.

## Complexity Tracking

Nenhuma violação aos Portões da Constituição (`G1`–`G8`) foi introduzida; não há exceções a justificar.
