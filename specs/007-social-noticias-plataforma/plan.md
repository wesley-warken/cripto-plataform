# Implementation Plan: Social, Notícias, Deep Chart e Experiência Multiplataforma (Shell da Plataforma) + Núcleo Fundacional (`shared`)

**Branch**: `007-social-noticias-plataforma` | **Date**: 2026-11-26 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/007-social-noticias-plataforma/spec.md`

## Summary

Este plano define o desenho arquitetural de dois pilares indissociáveis da plataforma unificada **Cripto & Stocks**: (1) o **núcleo fundacional transversal `com.cryptostocks.shared`** (Spring Security 7 endurecido sem login na Fase 1, `OwnerContextPort` com Java 25 `ScopedValue` + PostgreSQL `FORCE ROW LEVEL SECURITY` pronto para JWT/OAuth2 na Fase 2, `AiAnalysisPort` em Spring AI `2.0.2`, Bucket4j `8.22.0`, `SafeHttpClientPort` anti-SSRF/anti-XXE com Resilience4j `2.4.0`, `TextSanitizerPort` OWASP `20261110.1`, `GlobalProblemDetailHandler` RFC 9457 e migrações `V001`–`V009` incluindo `app_user`, `event_publication` do Spring Modulith e `V004` dedicada a helpers RLS e seed de referência — sem duplicar cotações/OHLCV de `002`/`004`/`005`) e (2) o **módulo `com.cryptostocks.platform` (`007`)** cobrindo o **Shell Global Unificado** (abertura direta no `Portfólio`, navegação responsiva desktop/mobile, submenus `Monitor → Notícias / Money Flow / Topo Hunter`, preferências globais persistidas com moeda padrão `USD` e resolvedor anti-redirecionamento para `BRL`), o módulo **Social** (ciclo consolidado a cada 30 min com Bluesky Public AppView e fontes públicas sem cota a cada 30 min + CoinGecko `/api/v3/search/trending` em cache de `60 min` [`720 req/mês`, `7,2%`] + degradação parcial graciosa para X/Twitter), a central curada de **Notícias** (`pl_news_item` ingerindo exclusivamente o feed unificado macro & cripto via Finnhub `/news?category=general,crypto` + RSS/Atom direto cripto/macro anti-XXE a cada 30 min, sem sobreposição com `st_stock_news` de `004`) e o **Deep Chart** (pipeline seguro de upload em 4 estágios até `10 MB` com Apache Tika `4.2.0` + guarda anti-bomb `16 MP` + re-codificação limpa TwelveMonkeys `3.14.0` sem EXIF + bloqueio absoluto de SVG + leitura multimodal via Gemini Free Vision / Ollama Local Vision com aviso amigável de cota e nova tentativa preservando a pré-visualização).

## Technical Context

**Language/Version**: Backend **Java 25 LTS** (Eclipse Temurin `25.x`, Virtual Threads e `ScopedValue`); Frontend **TypeScript `7.0.2`** (`strict: true`) sobre **React `19.3.1`**.

**Primary Dependencies**: Backend **Spring Boot `4.1.3`** (Spring Framework `7.0.x`, Spring Security `7.0.x`, Jakarta EE 11, Jackson 3 `tools.jackson.*`), **Spring Modulith `2.1.2`**, **Spring AI `2.0.2`** (`spring-ai-starter-model-google-genai` + `spring-ai-starter-model-ollama`), **Flyway `13.13.0`** + `spring-boot-starter-flyway`, **Caffeine `3.3.1`** (Spring Cache, Redis-ready), **Resilience4j `2.4.0`**, **Bucket4j `8.22.0`** (`bucket4j_jdk17-core`), **OWASP Java HTML Sanitizer `20261110.1`**, **Apache Tika Core `4.2.0`**, **TwelveMonkeys ImageIO `3.14.0`** (`imageio-core`, `imageio-jpeg`, `imageio-webp`); Frontend **Vite `8.4.0`**, **Tailwind CSS `4.3.5`** (`@tailwindcss/vite`), **React Router `8.5.3`**, **TanStack Query `5.108.4`**, **TanStack Table `8.21.3`**, **TradingView Lightweight Charts `5.3.0`**, **`lucide-react` `1.82.0`**, fontes self-hosted **`@fontsource-variable/plus-jakarta-sans` `5.3.0`** + **`@fontsource-variable/jetbrains-mono` `5.3.0`** (CSP `default-src 'self'`), micro-transições CSS GPU-accelerated **`transitions.dev`** (`transitions-dev@0.3.0`, Free Tier em `frontend/src/shared/motion/`, `prefers-reduced-motion` nativo) e componentes copy-owned **`reactbits.dev`** (`TS-TW` em `frontend/src/shared/components/reactbits/` via `shadcn`/`jsrepo` + **`motion` `14.14.0`**, zero GSAP), conforme [DESIGN.md](../../DESIGN.md).

**Storage**: **PostgreSQL 18 + TimescaleDB `2.31.2`** (`timescale/timescaledb:2.31.2-pg18`) como base única da instância com papel runtime não-superusuário `app_user` (`NOBYPASSRLS`) e `FORCE ROW LEVEL SECURITY` nas tabelas pessoais (`sh_user_favorites`, `pl_global_preference`, `pl_deep_chart_analysis`); migrações exclusivas **Flyway `V001`–`V009`** (`sh_*`, `event_publication` e `V004__shared_rls_helpers_and_reference_seed.sql` para helpers RLS e seed de referência — sem duplicar cotações ou OHLCV de `002`/`004`/`005`, preservando `V005` e `V006` intactas) e **`V070`–`V079`** (`pl_*`), evoluindo via sub-versões Flyway (`V009_1__...`, `V079_1__...`) após esgotamento do bloco, com `ddl-auto=validate` e `open-in-view=false`; armazenamento local isolado fora do webroot (`APP_DEEP_CHART_STORAGE_DIR`) contendo apenas imagens re-codificadas do Deep Chart nomeadas por UUID do servidor.

**Testing**: Backend **JUnit 5** + **AssertJ**, **Testcontainers `2.0.5`** (`testcontainers-postgresql` executando imagem real `timescale/timescaledb:2.31.2-pg18` + Flyway + verificação real de RLS sob `app_user`), **MockMvc / Spring Security Test** (headers OWASP, CORS, RFC 9457, Bucket4j `429`, upload seguro SVG/poliglota/>10MB/16MP), **Spring Modulith `ApplicationModules.verify()`** + **ArchUnit `1.5.1`**; Frontend **`tsc --noEmit`**, **Vitest `5.1.2`** + Testing Library; Supply Chain **OWASP Dependency-Check `13.0.0`**, **CycloneDX Maven Plugin** (SBOM) e `npm audit --audit-level=high`.

**Target Platform**: Aplicação web responsiva multiplataforma (Desktop e Mobile retrato/paisagem em navegadores modernos) servida por containers Linux Docker Compose (`timescaledb`, `backend`, `frontend` e perfis opcionais `redis` e `local-ai` Ollama).

**Project Type**: Aplicação web monorepo (Backend Monólito Modular Spring Modulith + Frontend SPA React/TypeScript + Infraestrutura Docker Compose).

**Performance Goals**: Navegação entre módulos em até 2 cliques/toques sem recarregamento completo (`SC-001`); listagem filtrada de Notícias em `<= 2s` (`SC-005`); degradação parcial de fonte social externa visível em `<= 3s` (`SC-004`); >= 95% das leituras de gráficos legíveis no Deep Chart concluídas em `<= 15s` (`SC-006`); cadência consolidada sustentável de 30 min para Social (Bluesky Public AppView `< 1%` da cota; CoinGecko `/api/v3/search/trending` em cache de `60 min` = `720 req/mês`, `7,2%`, mantendo o orçamento global CoinGecko Demo em `7.920/10.000 req/mês` = `79,2% < 80%` somado ao `002 radar`) e 30 min para Notícias (`< 1%` Finnhub Free + RSS/Atom com ETag).

**Constraints**: Zero dependências pagas de mercado/social/notícias/IA (100% fontes gratuitas ou Ollama local); ZERO uso de `double`/`float` ou `DOUBLE PRECISION`/`REAL`; upload Deep Chart rigidamente limitado a `<= 10 MB`, `<= 16 MP` e formatos reais PNG/JPEG/WebP (bloqueio absoluto de SVG/HTML/EXIF); Bucket4j estrito (`3 req/min` e `15 req/hora`) em endpoints de IA; 0% de redirecionamento acidental para pares `BRL` quando preferência for `USD` (`SC-003`); postura 100% informativa e não-custodial; zero transações `@Transactional` envolvendo chamadas HTTP externas ou IA.

**Scale/Scope**: Fundação transversal (`shared`) atendendo os 7 módulos de domínio da plataforma unificada (`001`–`007`) + 4 entregas funcionais de `007` (Shell Global & Preferências, Inteligência Social, Central de Notícias e Deep Chart) em base única da instância pronta para evolução multiusuário (Fase 2) sem migração destrutiva.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

### Avaliação Pré-Design (Antes da Fase 0) e Pós-Design (Após Fase 1)

| Gate | Princípio | Pré-Design (Fase 0) | Pós-Design (Fase 1) | Evidência Verificável nos Artefatos de `007` |
|---|---|---|---|---|
| **G1** | **Fronteiras Modulares e Pureza Hexagonal (Princípio I)** | **PASS** | **PASS** | `shared` marcado `@ApplicationModule(type = OPEN)` com portas canônicas; `platform` estruturado em `api/` (`@NamedInterface("api")`), `domain/` (Java puro, zero Spring/JPA/HTTP), `application/{port/in,port/out,service}` e `adapter/{in,out}`. Zero FKs SQL entre `pl_*` e `sh_*`; inversão de dependência em `CurrencyPreferencePort` garantindo grafo 100% acíclico verificado por `ApplicationModules.verify()` e `ArchUnit` ([modulith-api.md](contracts/modulith-api.md)). |
| **G2** | **Precisão Financeira, Temporal e Modelagem PostgreSQL/Flyway (Princípio II)** | **PASS** | **PASS** | Zero `double`/`float` em Java, SQL ou OpenAPI: `NUMERIC(20,8)`, `NUMERIC(28,8)`, `NUMERIC(10,4)` em PostgreSQL 18 + TimescaleDB `2.31.2`, `BigDecimal` + `WRITE_BIGDECIMAL_AS_PLAIN` (`DecimalString` no OpenAPI 3.1), todos os instantes em UTC (`Instant` / `TIMESTAMPTZ`), scripts exclusivos Flyway `V001`–`V009` (`sh_*`, `event_publication` e `V004` dedicada a helpers RLS/seed sem duplicar OHLCV/cotações de `002`/`004`/`005`) e `V070`–`V079` (`pl_*`) com política oficial de sub-versões (`V009_1__...`, `V079_1__...`), `ddl-auto=validate`, cache L1 Caffeine atrás de Spring Cache pronto para Redis ([data-model.md](data-model.md), [openapi.yaml](contracts/openapi.yaml)). |
| **G3** | **Fronteira de Titularidade (`owner_id`) e Prontidão para Login (Princípio III — NON-NEGOTIABLE)** | **PASS** | **PASS** | Acesso aberto direto sem login na Fase 1 (`FR-002`); `sh_user_favorites`, `pl_global_preference` e `pl_deep_chart_analysis` possuem `owner_id UUID NOT NULL` indexado + `ENABLE/FORCE ROW LEVEL SECURITY` sob papel `app_user` (`NOBYPASSRLS`) alimentado por `OwnerContextPort` (Java 25 `ScopedValue`) + `RlsJpaTransactionManager` (`set_config(..., true)`) + helper `sh_current_owner_id()` (`V004`), pronto para JWT/OAuth2 na Fase 2 sem alterar domínio ou schema ([research.md](research.md), [data-model.md](data-model.md)). |
| **G4** | **Hardening OWASP ASVS, Zero JPA na API e Segurança de I/O (Princípio III — NON-NEGOTIABLE)** | **PASS** | **PASS** | Spring Security 7 ativo com CSP estrito, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy`, HSTS, CORS por allowlist, Actuator restrito a `health`, zero `@Entity` em controllers (100% `record` + `@Valid`), allowlist de `ORDER BY`, OWASP HTML Sanitizer `20261110.1`, `SafeHttpClientPort` anti-SSRF/DNS-rebinding/no-redirect/anti-XXE, pipeline Deep Chart em 4 estágios (`<= 10 MB`, magic bytes + Tika `4.2.0`, `<= 16 MP`, TwelveMonkeys `3.14.0` sem EXIF, bloqueio SVG, storage isolado UUID), Bucket4j `8.22.0`, segredos apenas em env vars e erros RFC 9457 (`ProblemDetail`) sem stack trace ([research.md](research.md), [openapi.yaml](contracts/openapi.yaml)). |
| **G5** | **Fontes 100% Gratuitas, Reuso Centralizado e Degradação Graciosa (Princípio IV)** | **PASS** | **PASS** | Social em ciclo de 30 min via Bluesky Public AppView (30 min) + CoinGecko Trending em cache de `60 min` (`720 req/mês`, `7,2%`; orçamento global CoinGecko Demo reconciliado em `7.920/10.000 req/mês` = `79,2% < 80%` somado ao `002 radar` [`7.200/mês`, `72,0%`], com `2.080 req/mês` [`20,8%`] de folga e Resilience4j retry cap + backoff adaptativo) + Reddit OAuth2 opcional + degradação explícita para X/Twitter; Notícias (`pl_news_item`) exclusivamente feed unificado macro & cripto via Finnhub `/news?category=general,crypto` + RSS/Atom direto cripto/macro anti-XXE (30 min, zero duplicação com `st_stock_news` de `004`); Deep Chart via Gemini Free Vision (`gemini-2.5-flash`) ou Ollama Local (`qwen2.5vl:7b`/`gemma3:12b`) com aviso amigável `503` + retry preservando pré-visualização; Resilience4j + *stale-while-revalidate* em todas as integrações externas ([research.md](research.md)). |
| **G6** | **Engenharia Java/Spring Boot, Frontend React/TS e Contratos OpenAPI 3.1 (Princípio V)** | **PASS** | **PASS** | Java 25 (`record`, `sealed interface`, injeção por construtor, `@Transactional(readOnly = true)` em leituras, chamadas HTTP/IA fora de transação, Controllers enxutos); Frontend React `19.3.1` + TS `7.0.2` `strict` + Vite `8.4.0` + Tailwind `4.3.5` sincronizado ao OpenAPI 3.1 ([openapi.yaml](contracts/openapi.yaml)) e ao [DESIGN.md](../../DESIGN.md) (`lucide-react`, `@fontsource` self-hosted `Plus Jakarta Sans` + `JetBrains Mono`, `transitions.dev` com `prefers-reduced-motion`, `reactbits.dev` `TS-TW` + `motion` sem GSAP), zero `dangerouslySetInnerHTML`, `CurrencyContext` (`USD` padrão, 0% redirecionamento `BRL`), responsividade Desktop/Mobile e acessibilidade por teclado ([research.md](research.md)). |
| **G7** | **Pirâmide de Testes e Verificação de Supply Chain (Princípio V)** | **PASS** | **PASS** | Cobertura planejada nos 5 níveis: unitários de domínio (`CurrencyPairResolver`, `NonAdvisoryPolicyGuard`, pipeline de imagem), integração real com Testcontainers PostgreSQL 18 + TimescaleDB + Flyway + RLS (`app_user`), contrato/segurança `MockMvc` (headers, CORS, `413`/`415`/`422`/`429`/`503`, RFC 9457), arquiteturais (`Spring Modulith` + `ArchUnit`), frontend (`tsc --noEmit` + Vitest) e Supply Chain (`OWASP Dependency-Check 13.0.0` + SBOM `CycloneDX` + `npm audit`) ([quickstart.md](quickstart.md)). |
| **G8** | **Postura Estritamente Informativa e Não-Custodial (Princípio VI — NON-NEGOTIABLE)** | **PASS** | **PASS** | `universalNonAdvisoryNotice` na navegação, `nonAdvisoryNotice` em Social e Notícias, `nonAdvisoryDisclaimer` obrigatório e inseparável em `pl_deep_chart_analysis`, filtro determinístico `NonAdvisoryPolicyGuard` bloqueando linguagem prescritiva de compra/venda e zero custódia ou chaves de corretoras em todo o sistema ([openapi.yaml](contracts/openapi.yaml), [modulith-api.md](contracts/modulith-api.md)). |

> **Stack Travada da Plataforma (GA 2026)**: A plataforma padroniza **Java 25 LTS**, **Spring Boot `4.1.3`**, **Spring Modulith `2.1.2`**, **Spring AI `2.0.2`**, **PostgreSQL 18 + TimescaleDB `2.31.2`**, **React `19.3.1`**, **TypeScript `7.0.2`**, **Vite `8.4.0`**, **Tailwind CSS `4.3.5`**, **ArchUnit `1.5.1`** e **Testcontainers `2.0.5`** — 100% releases GA em ciclo ativo de suporte OSS, atendendo integralmente aos Princípios I e V e fortalecendo G7 sem qualquer conflito de versões legadas.

## Project Structure

### Documentation (this feature)

```text
specs/007-social-noticias-plataforma/
├── plan.md                      # Este arquivo (saída do /speckit-plan)
├── research.md                  # Fase 0: decisões técnicas 2026, segurança, fontes gratuitas e IA
├── data-model.md                # Fase 1: esquema shared (V001–V009) + platform (V070–V079) + RLS + máquina de estados
├── quickstart.md                # Fase 1: guia executável de validação funcional, segurança e testes
├── contracts/
│   ├── openapi.yaml             # Fase 1: contrato REST OpenAPI 3.1 (/platform, /social, /news, /deep-chart)
│   └── modulith-api.md          # Fase 1: portas públicas shared + API nomeada platform consumidas pelos 7 módulos
└── tasks.md                     # Fase 2 (/speckit-tasks — NÃO criado pelo /speckit-plan)
```

### Source Code (repository root)

```text
backend/
├── mvnw
├── mvnw.cmd
├── .mvn/wrapper/maven-wrapper.properties
├── pom.xml                                                 # Java 25, Spring Boot 4.1.3, Modulith 2.1.2, AI 2.0.2, OWASP/CycloneDX
└── src/
    ├── main/java/com/cryptostocks/
    │   ├── CryptoStocksApplication.java
    │   ├── shared/                                         # @ApplicationModule(type = OPEN) — Núcleo Fundacional
    │   │   ├── package-info.java
    │   │   ├── domain/                                     # OwnerId, CurrencyCode, MarketType, AssetSymbol, Money, QuotePairResolution, PageResult
    │   │   ├── port/                                       # OwnerContextPort, CurrencyPreferencePort, FxRatePort, FavoritePort, AiAnalysisPort, SafeHttpClientPort, TextSanitizerPort, AssetDirectoryPort
    │   │   ├── event/                                      # PreferencesUpdatedEvent, FavoriteToggledEvent, SocialCycleCompletedEvent, NewsCycleCompletedEvent
    │   │   ├── adapter/
    │   │   │   ├── security/                               # SecurityConfig (Spring Security 7), Bucket4jRateLimitFilter, OwnerContextFilter (ScopedValue), OutboundUrlValidator, SafeOutboundHttpClient, OwaspTextSanitizerAdapter, SecretRedactingConverter
    │   │   │   ├── persistence/                            # RlsJpaTransactionManager, SharedAssetEntity/Repository, FxRateRepository, DataSourceStatusRepository, UserFavoriteRepository
    │   │   │   ├── ai/                                     # RoutingAiAnalysisAdapter, GeminiAiAdapter, OllamaAiAdapter
    │   │   │   ├── cache/                                  # CaffeineCacheConfig, RedisCacheConfig (@Profile("redis"))
    │   │   │   └── web/                                    # GlobalProblemDetailHandler (RFC 9457), SortWhitelistResolver
    │   │   └── api/                                        # Contratos/DTOs transversais compartilhados (ProblemDetail, PageResponse; saúde via /actuator/health e endpoints de status por módulo)
    │   ├── portfolio/                                      # Feature 001 (api/, domain/, application/, adapter/)
    │   ├── radar/                                          # Feature 002 (api/, domain/, application/, adapter/)
    │   ├── monitor/                                        # Feature 003 (api/, domain/, application/, adapter/)
    │   ├── stocks/                                         # Feature 004 (api/, domain/, application/, adapter/)
    │   ├── bubble/                                         # Feature 005 (api/, domain/, application/, adapter/)
    │   ├── technicalanalysis/                              # Feature 006 (api/, domain/, application/, adapter/)
    │   └── platform/                                       # Feature 007 — @ApplicationModule(displayName = "Platform Shell, Social, News & Deep Chart", allowedDependencies = {"shared"})
    │       ├── package-info.java
    │       ├── api/                                        # @NamedInterface("api"): PlatformPreferenceApi, PlatformNavigationApi
    │       ├── domain/
    │       │   ├── preference/                             # GlobalPreference, QuotePairPolicy
    │       │   ├── social/                                 # SocialSignal, SocialInfluencer, SocialSourceStatus, EngagementScoreCalculator
    │       │   ├── news/                                   # MarketNewsItem, CitedAsset, NewsCategory
    │       │   └── deepchart/                              # DeepChartAnalysis, DeepChartStatus, NonAdvisoryPolicyGuard, ChartReading
    │       ├── application/
    │       │   ├── port/in/                                # GetNavigationUseCase, ManagePreferencesUseCase, QuerySocialUseCase, QueryNewsUseCase, AnalyzeDeepChartUseCase, ManageDeepChartHistoryUseCase
    │       │   ├── port/out/                               # GlobalPreferenceRepositoryPort, SocialRepositoryPort, NewsRepositoryPort, DeepChartRepositoryPort, SocialFeedProviderPort, NewsFeedProviderPort, ChartImageSanitizerPort, ChartImageStoragePort
    │       │   └── service/                                # NavigationService, GlobalPreferenceService (implements CurrencyPreferencePort via DIP), SocialAggregationService, MarketNewsService, DeepChartAnalysisService
    │       └── adapter/
    │           ├── in/web/                                 # PlatformController, SocialController, NewsController, DeepChartController + Java record DTOs (@Valid)
    │           ├── in/scheduler/                           # SocialRefreshScheduler (ciclo 30m: Bluesky 30m, CoinGecko Trending cache 60m), NewsRefreshScheduler (30m)
    │           ├── out/persistence/                        # Entidades JPA pl_* separadas do domínio + Spring Data repos + mappers
    │           ├── out/social/                             # BlueskyPublicAdapter, CoinGeckoTrendingAdapter (cache 60m), RedditOptionalOAuthAdapter, XTwitterDegradedStatusAdapter
    │           ├── out/news/                               # FinnhubNewsAdapter (/news?category=general,crypto), XxeHardenedRssAtomAdapter (cripto/macro)
    │           └── out/storage/                            # FourStageImageSecurityPipeline (Tika 4.2 + 16MP + TwelveMonkeys 3.14), LocalIsolatedChartStorageAdapter
    ├── main/resources/
    │   ├── application.yml                                 # Perfis default, dev, prod, redis, local-ai; multipart <= 10MB; ddl-auto=validate; open-in-view=false
    │   ├── logback-spring.xml                              # JSON ECS estruturado + mascaramento de segredos e anti-Log Injection
    │   └── db/migration/
    │       ├── V001__shared_extensions_and_roles.sql       # Shared foundation (V001–V009)
    │       ├── V002__shared_event_publication.sql
    │       ├── V003__shared_assets_and_fx.sql
    │       ├── V004__shared_rls_helpers_and_reference_seed.sql # Helpers RLS (app.current_owner_id) + seed de referência (zero duplicação de OHLCV/quotes)
    │       ├── V005__shared_data_source_status.sql
    │       ├── V006__shared_user_favorites.sql
    │       ├── V070__platform_navigation_and_preferences.sql # Platform module (V070–V079)
    │       ├── V071__platform_social_intelligence.sql
    │       ├── V072__platform_market_news.sql
    │       └── V073__platform_deep_chart_analysis.sql
    └── test/java/com/cryptostocks/
        ├── ArchitectureModularityTest.java                 # Spring Modulith ApplicationModules.verify() + ArchUnit Hexagonal/BigDecimal
        ├── shared/                                         # Testes Security Headers, CORS, Bucket4j 429, SSRF, Sanitizer, RLS app_user (Testcontainers)
        └── platform/                                       # Testes unitários domínio + MockMvc contratos/uploads seguros + Testcontainers PG18

frontend/
├── package.json                                            # React 19.3.1, TS 7.0.2, Vite 8.4.0, Tailwind 4.3.5, TanStack, Lightweight Charts 5.3.0, lucide-react 1.82.0, motion 14.14.0, @fontsource-variable/{plus-jakarta-sans,jetbrains-mono} 5.3.0, Vitest 5.1.2
├── components.json                                         # Registry @react-bits ("https://reactbits.dev/r/{name}.json") para componentes TS-TW copy-owned
├── vite.config.ts
├── tsconfig.json                                           # strict: true
└── src/
    ├── main.tsx                                            # Imports locais @fontsource-variable/plus-jakarta-sans e @fontsource-variable/jetbrains-mono (CSP 'self')
    ├── index.css                                           # @import "tailwindcss"; + @theme Obsidian Precision / Porcelain & Emerald + tokens transitions.dev (_root.css) + prefers-reduced-motion (DESIGN.md)
    ├── app/                                                # Shell Unificado da Plataforma (007)
    │   ├── router.tsx                                      # Rota inicial "/" -> "/portfolio" + todas as rotas dos 7 módulos e submenus
    │   ├── providers/                                      # QueryProvider, CurrencyContext (USD default, 0% redirecionamento BRL), ThemeProvider (Dark Obsidian padrão / Light Porcelain)
    │   ├── layout/                                         # AppShell, TopNavBar, MobileNavDrawer, MonitorDropdown, CurrencySelector, GlobalNonAdvisoryFooter
    │   └── pages/                                          # FutureExtensionBannerPage (Money Flow & Topo Hunter)
    ├── shared/
    │   ├── api/                                            # Cliente HTTP tipado gerado/sincronizado do OpenAPI 3.1 + parser RFC 9457 ProblemDetail
    │   ├── motion/                                         # Receitas CSS GPU-accelerated transitions.dev (npx transitions-dev add <slug> --dir frontend/src/shared/motion: tabs-sliding, menu-dropdown, modal, panel-reveal, card-resize, accordion, number-pop-in, spinning-counter, icon-swap, success-check, error-state-shake, skeleton-reveal, tooltip, toast, banner-stacking, toggle, checkbox-check, input-clear-dissolve, thinking-states, streaming-text)
    │   ├── components/                                     # TradingViewChart (v5 addSeries), DataTable, KpiStatRow, NonAdvisoryNotice, StaleDataBadge, MarketSessionBadge, ProblemDetailAlert, SafeExternalLink
    │   │   └── reactbits/                                  # Componentes copy-owned reactbits.dev TS-TW (npx shadcn@latest add @react-bits/<Name>-TS-TW: CountUp-TS-TW, Counter-TS-TW, SpotlightCard-TS-TW, GlareHover-TS-TW, ClickSpark-TS-TW, DecryptedText-TS-TW, BlurText-TS-TW [useReducedMotion], StatusMark-TS-TW, AnimatedList-TS-TW [lucide-react], DotGrid-TS-TW, Beams-TS-TW)
    │   └── utils/                                          # Formatadores decimais/moeda (sem float drift) e resolução de link de par
    └── features/
        ├── portfolio/                                      # Feature 001
        ├── radar/                                          # Feature 002
        ├── monitor/                                        # Feature 003
        ├── stocks/                                         # Feature 004
        ├── bubble/                                         # Feature 005
        ├── technical-analysis/                             # Feature 006
        ├── social/                                         # Feature 007: SocialRankingPage, AssetSocialDetailDrawer, InfluencerList, SourceDegradationBanner
        ├── news/                                           # Feature 007: NewsFeedPage, NewsFilterBar, NewsCard (ativos clicáveis com moeda preservada), EmptyNewsState
        └── deep-chart/                                     # Feature 007: DeepChartPage, SecureChartUploader (<= 10MB), AnalysisResultPanel, PartialScaleNotice, QuotaRetryBanner, AnalysisHistoryList

infra/
├── docker-compose.yml                                      # timescaledb (2.31.2-pg18), backend, frontend + perfis opcionais redis e local-ai (ollama)
├── db/init/01-init-roles-extensions.sql                    # Criação dos papéis migrator e app_user (NOBYPASSRLS) + timescaledb/pgcrypto
└── .env.example                                            # Variáveis documentadas sem segredos reais
```

**Structure Decision**: Foi selecionada a topologia de **Monorepo Web Full-Stack (Backend Monólito Modular Spring Modulith + Frontend SPA React/TypeScript + Infra Docker Compose)**, mantendo alinhamento exato com o Mapa Canônico da Constituição (7 módulos de domínio + 1 núcleo transversal `shared`) e zero colisão entre Features `001`–`007` nos pacotes Java, blocos Flyway (`V001`–`V009` e `V070`–`V079`), prefixos de tabela (`sh_*`, `pl_*`), namespaces REST (`/api/v1/platform`, `/api/v1/social`, `/api/v1/news`, `/api/v1/deep-chart`) e pastas de features do frontend (`frontend/src/app/`, `frontend/src/features/social/`, `frontend/src/features/news/`, `frontend/src/features/deep-chart/`).

## Architectural Governance Policies (Cross-Module Alignment)

### 1. Fontes Únicas da Verdade para Cotações/OHLCV e Notícias (Zero Duplicação)
- **Cotações e OHLCV**: `shared` (`V001`–`V009`) **NÃO** possui tabelas de cotações spot nem de candles OHLCV (`V004` foi consolidada como `V004__shared_rls_helpers_and_reference_seed.sql`, preservando `V005__shared_data_source_status.sql` e `V006__shared_user_favorites.sql` intactas para todas as referências cruzadas em `001`/`002`). As únicas Fontes da Verdade (*Single Sources of Truth*) são:
  - **`002 radar`**: `rd_ohlcv_candle` e snapshots de cripto, expostos via `com.cryptostocks.radar.api.CryptoMarketDataPort`;
  - **`004 stocks`**: `st_stock_quote_snapshot` e `st_stock_ohlcv_daily`, expostos via `com.cryptostocks.stocks.api.UsStocksMarketDataPort`;
  - **`005 bubble`**: `bb_b3_quote_snapshot` para o mercado B3.
- **Notícias (`004` vs `007`)**: `pl_news_item` (`007 platform`) ingere exclusivamente o **feed unificado macro & cripto** (RSS/Atom direto de publishers cripto/macro com XXE desabilitado + Finnhub `/news?category=general,crypto`), enquanto `st_stock_news` (`004 stocks`) detém com exclusividade **notícias corporativas e específicas por ticker de ações dos EUA** via Finnhub `/company-news` + SEC EDGAR 8-K — **zero coleta duplicada** dos mesmos feeds RSS.

### 2. Orçamento Reconciliado da Plataforma — CoinGecko Demo API (`10.000 req/mês`)
- O módulo **Social (`007`)** mantém o ciclo global de atualização de **30 minutos** (Bluesky Public AppView e demais feeds públicos sem cota a cada 30 min, atendendo integralmente `007/spec.md`), enquanto o adaptador `CoinGeckoTrendingAdapter` (`/api/v3/search/trending`) opera com **cache de `60 minutos`** (`720 req/mês`, `7,2%` da cota mensal):
  - **`002 radar`**: `7.200 req/mês` (`72,0%`)
  - **`007 platform`**: `720 req/mês` (`7,2%`, `/api/v3/search/trending` a cada `60 min`)
  - **Total reconciliado**: **`7.920 req/mês` (`79,2% < 80%`)**, mantendo **`2.080 req/mês` (`20,8%`)** de margem (*headroom*) protegida por **Resilience4j retry cap** e **backoff adaptativo** (ampliando TTL em caso de `429`), assegurando consumo real `< 80%` inclusive com retries.

### 3. Política Oficial de Subversionamento Pós-Bloco Flyway
- Cada módulo possui um bloco primário exclusivo de migrações Flyway: `V001`–`V009` (`shared`), `V010`–`V019` (`001 portfolio`), `V020`–`V029` (`002 radar`), `V030`–`V039` (`003 monitor`), `V040`–`V049` (`004 stocks`), `V050`–`V059` (`005 bubble`), `V060`–`V069` (`006 technicalanalysis`) e `V070`–`V079` (`007 platform`).
- **Regra obrigatória pós-bloco**: após o esgotamento do bloco primário de qualquer módulo, todas as migrações futuras **DEVEM** utilizar sub-versões Flyway ancoradas no último número daquele bloco (ex.: `V009_1__...`, `V009_2__...`, `V049_1__...`, `V079_1__...`) e **nunca** invadir o intervalo numérico reservado a outro módulo.

## Complexity Tracking

Nenhuma violação aos Princípios I–VI ou aos Portões `G1`–`G8` foi introduzida neste plano; portanto, nenhuma exceção arquitetural exige justificativa.
