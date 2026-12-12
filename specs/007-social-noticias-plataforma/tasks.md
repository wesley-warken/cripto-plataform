# Tasks: Social, Notícias, Deep Chart e Experiência Multiplataforma (Shell da Plataforma) + Núcleo Fundacional (`shared`)

**Input**: Documentos de design em `/specs/007-social-noticias-plataforma/`
**Prerequisites**: [plan.md](plan.md) (obrigatório), [spec.md](spec.md) (obrigatório), [research.md](research.md), [data-model.md](data-model.md), [contracts/openapi.yaml](contracts/openapi.yaml), [contracts/modulith-api.md](contracts/modulith-api.md), [quickstart.md](quickstart.md), [DESIGN.md](../../DESIGN.md), [constitution.md](../../.specify/memory/constitution.md)

**Tests**: Incluídos obrigatoriamente em toda User Story e na fundação `shared` conforme Princípio V / Gate G7 da Constituição (unitários de domínio `BigDecimal`, integração real `Testcontainers` PostgreSQL 18 + TimescaleDB + Flyway + RLS sob `app_user`, contrato/segurança `MockMvc`, arquiteturais `Spring Modulith` + `ArchUnit` e frontend `tsc --noEmit` + `Vitest`).

**Organization**: As tarefas seguem estritamente a ordem de prioridade das User Stories de [spec.md](spec.md), precedidas pela fundação transversal `shared` e visual `DESIGN.md` que **desbloqueia todos os 7 módulos (`001`–`007`)** da plataforma **BitKryn**.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: User Story correspondente (`US1`, `US2`, `US3`, `US4`) — presente **exclusivamente** nas fases de User Stories (Fases 3–6)
- Todos os caminhos de arquivo seguem exatamente a estrutura de [plan.md](plan.md) (`backend/`, `frontend/`, `infra/`)

## Path Conventions

- **Backend (Spring Modulith / Java 25)**: `backend/src/main/java/com/cryptostocks/{shared,platform}/...`, `backend/src/main/resources/...`, `backend/src/test/java/com/cryptostocks/...`
- **Frontend (React 19 / TypeScript 7 / Vite 8 / Tailwind 4)**: `frontend/src/{app,shared,features}/...`
- **Infraestrutura**: `infra/`

---

## Phase 1: Setup (Bootstrap do Monorepo, Infraestrutura e Fundação `DESIGN.md`)

**Purpose**: Inicializar o monorepo backend/frontend/infra com a stack GA 2026 travada, o ambiente PostgreSQL 18 + TimescaleDB e a base visual e de movimento definida em [DESIGN.md](../../DESIGN.md).

- [X] T001 Criar estrutura base de diretórios do monorepo (`backend/`, `frontend/`, `infra/`) e wrapper Maven em `backend/mvnw`, `backend/mvnw.cmd` e `backend/.mvn/wrapper/maven-wrapper.properties`
- [X] T002 Configurar `backend/pom.xml` com Java 25 LTS, Spring Boot `4.1.3`, Spring Modulith `2.1.2`, Spring AI `2.0.2` (`spring-ai-starter-model-google-genai`, `spring-ai-starter-model-ollama`), Flyway `13.13.0` (`spring-boot-starter-flyway`), Caffeine `3.3.1`, Resilience4j `2.4.0`, Bucket4j `8.22.0` (`bucket4j_jdk17-core`), Apache Tika Core `4.2.0`, TwelveMonkeys ImageIO `3.14.0` (`imageio-core`, `imageio-jpeg`, `imageio-webp`), OWASP Java HTML Sanitizer `20261110.1`, ArchUnit `1.5.1`, Testcontainers `2.0.5` (`testcontainers-postgresql`), OWASP Dependency-Check `13.0.0` e CycloneDX Maven Plugin
- [X] T003 [P] Configurar `frontend/package.json`, `frontend/vite.config.ts` (incluindo proxy `/api` → `http://localhost:8080` compatível com `connect-src 'self'`) e `frontend/tsconfig.json` (`strict: true`) com React `19.3.1`, TypeScript `7.0.2`, Vite `8.4.0`, Tailwind CSS `4.3.5` (`@tailwindcss/vite`), React Router `8.5.3`, TanStack Query `5.108.4`, TanStack Table `8.21.3`, TradingView Lightweight Charts `5.3.0`, `lucide-react` `1.82.0`, `@fontsource-variable/plus-jakarta-sans` `5.3.0`, `@fontsource-variable/jetbrains-mono` `5.3.0`, `motion` `14.14.0` e Vitest `5.1.2` + Testing Library (zero GSAP, zero Google Fonts CDN)
- [X] T004 [P] Configurar registry `@react-bits` (`https://reactbits.dev/r/{name}.json`) em `frontend/components.json` completo (`$schema`, `style`, `tsx: true`, `tailwind`, `aliases`) para componentes `TS-TW` copy-owned
- [X] T005 [P] Criar orquestração Docker Compose em `infra/docker-compose.yml` (`timescale/timescaledb:2.31.2-pg18`, `backend`, `frontend` com reverse proxy `/api` para manter `connect-src 'self'`, e perfis opcionais `redis` e `local-ai` Ollama), script de inicialização `infra/db/init/01-init-roles-extensions.sql` (papéis `migrator` e `app_user` com `NOBYPASSRLS`, extensões `timescaledb` e `pgcrypto`) e modelo `infra/.env.example` sem segredos reais
- [X] T006 [P] Configurar propriedades de runtime em `backend/src/main/resources/application.yml` (perfis `default`, `dev`, `prod`, `redis`, `local-ai`; `spring.threads.virtual.enabled=true`; `ddl-auto=validate`; `open-in-view=false`; Jackson 3 `WRITE_BIGDECIMAL_AS_PLAIN`; multipart `max-file-size=10MB` / `max-request-size=11MB`; `spring.mvc.problemdetails.enabled=true`; Actuator restrito a `health` sem detalhes) e logging estruturado ECS anti-Log Injection com redação de segredos em `backend/src/main/resources/logback-spring.xml`
- [X] T007 [P] Configurar fontes self-hosted (`@fontsource-variable/plus-jakarta-sans` e `@fontsource-variable/jetbrains-mono`) em `frontend/src/main.tsx` e tokens visuais de `DESIGN.md` em `frontend/src/index.css` (`@import "tailwindcss";`, `@theme inline` *Obsidian Precision & Krypton Emerald* padrão e `[data-theme="light"]` *Porcelain & Emerald* com `--action-strong` `#047857` e `--action-tint` `0.08`, zero violeta `OKLCH 270°–330°`, raios `data-radius="precision"` `6/10/12px`, tokens `transitions.dev`, `::selection`, `caret-color`, `:focus-visible` e `@media (prefers-reduced-motion: reduce)`)
- [X] T008 [P] Instalar somente os 20 slugs gratuitos curados de `transitions-dev@0.3.0` (sem usar `--free`) em `frontend/src/shared/motion/` (`tabs-sliding`, `menu-dropdown`, `modal`, `panel-reveal`, `card-resize`, `accordion`, `number-pop-in`, `spinning-counter`, `icon-swap`, `success-check`, `error-state-shake`, `skeleton-reveal`, `tooltip`, `toast`, `banner-stacking`, `toggle`, `checkbox-check`, `input-clear-dissolve`, `thinking-states`, `streaming-text`; banidos `card-tilt`, `like-button`, `avatar-group-hover`)
- [X] T009 [P] Instalar e adaptar os 11 componentes `TS-TW` copy-owned de `reactbits.dev` em `frontend/src/shared/components/reactbits/` (`CountUp-TS-TW`, `Counter-TS-TW`, `SpotlightCard-TS-TW`, `GlareHover-TS-TW`, `ClickSpark-TS-TW`, `DecryptedText-TS-TW`, `BlurText-TS-TW` encapsulado obrigatoriamente com `useReducedMotion()` de `motion/react`, `StatusMark-TS-TW`, `AnimatedList-TS-TW` substituindo `@hugeicons/*` por `lucide-react`, `DotGrid-TS-TW` e `Beams-TS-TW` lazy-loaded com pausa via `IntersectionObserver`)

---

## Phase 2: Foundational (Núcleo Transversal `shared`, Migrações `V001`–`V006` + `V070`–`V073` e Base Frontend)

**Purpose**: Construir a fundação transversal `com.cryptostocks.shared` (`@ApplicationModule(type = OPEN)`), o esquema PostgreSQL 18 + TimescaleDB + `FORCE ROW LEVEL SECURITY` e a biblioteca compartilhada do frontend que **BLOQUEIAM** todas as User Stories de `007` e todos os módulos `001`–`006`.

**⚠️ CRITICAL**: Nenhuma User Story (nem nenhum módulo `001`–`006`) pode iniciar antes da conclusão integral desta fase.

### Módulos Spring Modulith e Migrações Flyway (`V001`–`V006` e `V070`–`V073`)

- [X] T010 Criar entrypoint `backend/src/main/java/com/cryptostocks/CryptoStocksApplication.java` e descritores Spring Modulith em `backend/src/main/java/com/cryptostocks/shared/package-info.java` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`), `backend/src/main/java/com/cryptostocks/platform/package-info.java` (`@ApplicationModule(displayName = "Platform Shell, Social, News & Deep Chart", allowedDependencies = {"shared"})`) e `backend/src/main/java/com/cryptostocks/platform/api/package-info.java` (`@NamedInterface("api")`)
- [X] T011 Criar migrações Flyway `backend/src/main/resources/db/migration/V001__shared_extensions_and_roles.sql` (extensões `timescaledb`/`pgcrypto` e privilégios DML mínimos para `app_user` `NOBYPASSRLS`) e `backend/src/main/resources/db/migration/V002__shared_event_publication.sql` (Spring Modulith Outbox aplicando integralmente os tipos/restrições de `data-model.md` para `event_publication.id`, `event_publication.listener_id`, `event_publication.event_type`, `event_publication.serialized_event`, `event_publication.publication_date`, `event_publication.completion_date` e índices parciais)
- [X] T012 Criar migrações Flyway `backend/src/main/resources/db/migration/V003__shared_assets_and_fx.sql` (tabelas `sh_assets`, `sh_fx_rates` e hipertabela TimescaleDB `sh_fx_rate_history` com restrições de `data-model.md` para `sh_assets.id`, `sh_assets.symbol`, `sh_assets.market_type`, `sh_assets.display_name`, `sh_assets.primary_quote_currency`, `sh_assets.available_quote_currencies`, `sh_assets.is_stablecoin`, `sh_assets.market_cap_rank`, `sh_assets.coingecko_id`, `sh_assets.binance_symbol`, `sh_assets.cik`, `sh_assets.active`, `sh_assets.created_at`, `sh_assets.updated_at`; `sh_fx_rates.pair_code`, `sh_fx_rates.rate`, `sh_fx_rates.daily_change_pct`, `sh_fx_rates.source_provider`, `sh_fx_rates.as_of`, `sh_fx_rates.stale`, `sh_fx_rates.updated_at`; `sh_fx_rate_history.pair_code`, `sh_fx_rate_history.recorded_at`, `sh_fx_rate_history.rate`) e `backend/src/main/resources/db/migration/V004__shared_rls_helpers_and_reference_seed.sql` (funções `sh_current_owner_id()` / `sh_set_current_owner_id(UUID)` + seed idempotente em `sh_assets`/`sh_fx_rates` — **ZERO** `sh_market_quotes` ou `sh_ohlcv_candles`)
- [X] T013 Criar migrações Flyway `backend/src/main/resources/db/migration/V005__shared_data_source_status.sql` (restrições de `data-model.md` para `sh_data_source_status.source_key`, `sh_data_source_status.domain_owner`, `sh_data_source_status.status`, `sh_data_source_status.last_success_at`, `sh_data_source_status.last_attempt_at`, `sh_data_source_status.next_retry_at`, `sh_data_source_status.consecutive_failures`, `sh_data_source_status.detail_message`, `sh_data_source_status.updated_at`) e `backend/src/main/resources/db/migration/V006__shared_user_favorites.sql` (restrições de `data-model.md` para `sh_user_favorites.owner_id`, `sh_user_favorites.asset_id`, `sh_user_favorites.created_at` + `ENABLE/FORCE ROW LEVEL SECURITY` `AS RESTRICTIVE` para `app_user` via `sh_current_owner_id()`)
- [X] T014 Criar migrações Flyway do módulo `platform` em `backend/src/main/resources/db/migration/V070__platform_navigation_and_preferences.sql` (tabelas + seed dos módulos/submenus com restrições de `data-model.md` para `pl_navigation_module.module_key`, `pl_navigation_module.parent_key`, `pl_navigation_module.label_pt_br`, `pl_navigation_module.route_path`, `pl_navigation_module.display_order`, `pl_navigation_module.is_default_landing`, `pl_navigation_module.availability_status`, `pl_navigation_module.future_notice_pt_br`; `pl_global_preference.owner_id`, `pl_global_preference.preferred_currency`, `pl_global_preference.last_active_module`, `pl_global_preference.display_timezone`, `pl_global_preference.version`, `pl_global_preference.created_at`, `pl_global_preference.updated_at` + `FORCE RLS`) e `backend/src/main/resources/db/migration/V071__platform_social_intelligence.sql` (restrições de `data-model.md` para `pl_social_source_status.source_code`, `pl_social_source_status.display_name`, `pl_social_source_status.source_tier`, `pl_social_source_status.availability_status`, `pl_social_source_status.is_degraded`, `pl_social_source_status.user_notice_pt_br`, `pl_social_source_status.last_success_at`, `pl_social_source_status.last_attempt_at`, `pl_social_source_status.next_retry_at`, `pl_social_source_status.updated_at`; `pl_social_signal.id`, `pl_social_signal.asset_symbol`, `pl_social_signal.asset_name`, `pl_social_signal.rank_position`, `pl_social_signal.mention_count`, `pl_social_signal.interaction_count`, `pl_social_signal.engagement_score`, `pl_social_signal.activity_delta_pct`, `pl_social_signal.trending_rank`, `pl_social_signal.contributing_sources`, `pl_social_signal.snapshot_at`, `pl_social_signal.stale`, `pl_social_signal.updated_at`; `pl_social_influencer.id`, `pl_social_influencer.signal_id`, `pl_social_influencer.asset_symbol`, `pl_social_influencer.source_network`, `pl_social_influencer.profile_handle`, `pl_social_influencer.display_name`, `pl_social_influencer.profile_url`, `pl_social_influencer.follower_count`, `pl_social_influencer.interaction_total`, `pl_social_influencer.mention_count`, `pl_social_influencer.relevance_score`, `pl_social_influencer.captured_at`)
- [X] T015 Criar migrações Flyway do módulo `platform` em `backend/src/main/resources/db/migration/V072__platform_market_news.sql` (restrições de `data-model.md` para `pl_news_item.id`, `pl_news_item.canonical_url`, `pl_news_item.url_hash`, `pl_news_item.title`, `pl_news_item.summary`, `pl_news_item.source_name`, `pl_news_item.source_host`, `pl_news_item.categories`, `pl_news_item.language`, `pl_news_item.published_at`, `pl_news_item.fetched_at`; `pl_news_asset_mention.news_id`, `pl_news_asset_mention.asset_symbol`, `pl_news_asset_mention.market_type`, `pl_news_asset_mention.display_label` + índices GIN e `UPPER(asset_symbol)`) e `backend/src/main/resources/db/migration/V073__platform_deep_chart_analysis.sql` (restrições de `data-model.md` para `pl_deep_chart_analysis.id`, `pl_deep_chart_analysis.owner_id`, `pl_deep_chart_analysis.status`, `pl_deep_chart_analysis.sanitized_image_key`, `pl_deep_chart_analysis.detected_original_mime`, `pl_deep_chart_analysis.sanitized_mime_type`, `pl_deep_chart_analysis.sanitized_size_bytes`, `pl_deep_chart_analysis.image_width`, `pl_deep_chart_analysis.image_height`, `pl_deep_chart_analysis.market_hint`, `pl_deep_chart_analysis.detected_symbol`, `pl_deep_chart_analysis.detected_timeframe`, `pl_deep_chart_analysis.price_scale_detected`, `pl_deep_chart_analysis.predominant_trend`, `pl_deep_chart_analysis.observed_patterns`, `pl_deep_chart_analysis.support_regions`, `pl_deep_chart_analysis.resistance_regions`, `pl_deep_chart_analysis.technical_summary`, `pl_deep_chart_analysis.partial_scale_notice`, `pl_deep_chart_analysis.failure_code`, `pl_deep_chart_analysis.failure_guidance`, `pl_deep_chart_analysis.non_advisory_disclaimer`, `pl_deep_chart_analysis.ai_provider_used`, `pl_deep_chart_analysis.ai_model_used`, `pl_deep_chart_analysis.processing_duration_ms`, `pl_deep_chart_analysis.created_at`, `pl_deep_chart_analysis.updated_at` + `FORCE RLS` para `app_user`)

### Domínio, Portas, Segurança, Persistência e IA do Núcleo `shared`

- [X] T016 [P] Implementar objetos de valor canônicos em `backend/src/main/java/com/cryptostocks/shared/domain/` (`OwnerId.java`, `CurrencyCode.java`, `MarketType.java`, `AssetSymbol.java`, `Money.java`, `QuotePairResolution.java`, `DataFreshnessStatus.java`, `PageResult.java`) com Java 25 `record`, `BigDecimal` + `RoundingMode.HALF_EVEN` (zero `double`/`float`) e `Instant` UTC conforme `contracts/modulith-api.md`
- [X] T017 [P] Definir as 8 portas canônicas em `backend/src/main/java/com/cryptostocks/shared/port/` (`OwnerContextPort.java`, `CurrencyPreferencePort.java` com `updatePreferredCurrency(CurrencyCode)`, `FxRatePort.java`, `FavoritePort.java`, `AiAnalysisPort.java`, `SafeHttpClientPort.java`, `TextSanitizerPort.java`, `AssetDirectoryPort.java` com `UUID id` em `AssetDescriptor`, `findById`, `findAllByIds` e `findOrRegisterAsset`) e os 4 eventos públicos em `backend/src/main/java/com/cryptostocks/shared/event/` (`PreferencesUpdatedEvent.java`, `FavoriteToggledEvent.java`, `SocialCycleCompletedEvent.java`, `NewsCycleCompletedEvent.java`) conforme `contracts/modulith-api.md`
- [X] T018 [P] Implementar contratos transversais em `backend/src/main/java/com/cryptostocks/shared/api/` (`FieldViolation.java`, `PageResponse.java`) e infraestrutura web em `backend/src/main/java/com/cryptostocks/shared/adapter/web/GlobalProblemDetailHandler.java` (RFC 9457 com 9 propriedades base + `additionalProperties: true` para extensões `429`/`503`, zero stack trace/SQL) e `backend/src/main/java/com/cryptostocks/shared/adapter/web/SortWhitelistResolver.java`
- [X] T019 [P] Implementar `OwnerContextPort` com Java 25 `ScopedValue<OwnerId>` em `backend/src/main/java/com/cryptostocks/shared/adapter/security/OwnerContextFilter.java` (Fase 1 `DEFAULT_INSTANCE_OWNER`, pronto para `jwt.getSubject()` na Fase 2) e `backend/src/main/java/com/cryptostocks/shared/adapter/persistence/RlsJpaTransactionManager.java` executando `sh_set_current_owner_id(:ownerId)` (`set_config('app.current_owner_id', ?, true)`) por transação HikariCP
- [X] T020 [P] Implementar Spring Security 7 endurecido em `backend/src/main/java/com/cryptostocks/shared/adapter/security/SecurityConfig.java` (stateless, default-deny, CSP `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy`, HSTS, CORS allowlist `APP_CORS_ALLOWED_ORIGINS` com `allowedHeaders` contendo `Idempotency-Key` + `Authorization` e `exposedHeaders` contendo `Retry-After` + `X-Request-Id`) e rate limiting em `backend/src/main/java/com/cryptostocks/shared/adapter/security/Bucket4jRateLimitFilter.java` (`120 req/min` leitura, `30 req/min` escrita, `3 req/min` + `15 req/hora` em IA/refresh retornando `429` RFC 9457 + `Retry-After`)
- [X] T021 [P] Implementar proteções de I/O e sanitização em `backend/src/main/java/com/cryptostocks/shared/adapter/security/OutboundUrlValidator.java` (allowlist HTTPS + validação DNS bloqueando loopback/RFC1918/link-local/metadata/ULA contra SSRF/DNS-rebinding), `SafeOutboundHttpClient.java` (`SafeHttpClientPort` sobre `RestClient` com `Redirect.NEVER`, timeouts, teto de payload e Resilience4j `2.4.0`), `OwaspTextSanitizerAdapter.java` (`TextSanitizerPort` com OWASP HTML Sanitizer `20261110.1`, Unicode NFC, anti-Log Injection e `enforceNonAdvisoryTone`) e `SecretRedactingConverter.java`
- [X] T022 [P] Implementar persistência compartilhada e adaptadores de porta em `backend/src/main/java/com/cryptostocks/shared/adapter/persistence/` (`SharedAssetEntity.java`, `SharedAssetRepository.java`, `AssetDirectoryAdapter.java` implementando `findById`/`findAllByIds`/`findOrRegisterAsset`, `FxRateEntity.java` com `dailyChangePct`, `FxRateHistoryEntity.java`, `FxRateRepository.java`, `FxRateAdapter.java` via AwesomeAPI + fallback Frankfurter/ECB sobre `SafeHttpClientPort`, `DataSourceStatusEntity.java`, `DataSourceStatusRepository.java`, `UserFavoriteEntity.java`, `UserFavoriteRepository.java`, `FavoriteAdapter.java` publicando `FavoriteToggledEvent` no Outbox), respeitando as definições de `data-model.md` (`sh_assets.*`, `sh_fx_rates.*`, `sh_fx_rate_history.*`, `sh_data_source_status.*`, `sh_user_favorites.*`)
- [X] T023 [P] Implementar camada de cache L1/L2 em `backend/src/main/java/com/cryptostocks/shared/adapter/cache/` (`CaffeineCacheConfig.java`, `RedisCacheConfig.java` sob `@Profile("redis")`) e adaptadores de IA gratuita/local em `backend/src/main/java/com/cryptostocks/shared/adapter/ai/` (`RoutingAiAnalysisAdapter.java`, `GeminiAiAdapter.java` Spring AI `2.0.2` `gemini-2.5-flash`, `OllamaAiAdapter.java` `qwen2.5vl:7b`/`gemma3:12b` com `BeanOutputConverter` e Resilience4j `TimeLimiter 30s`/`CircuitBreaker` fora de `@Transactional`)

### Base Compartilhada Frontend e Verificação Arquitetural/Segurança da Fundação

- [X] T024 [P] Implementar cliente HTTP tipado sincronizado ao `contracts/openapi.yaml` e parser RFC 9457 em `frontend/src/shared/api/client.ts`, `frontend/src/shared/api/types.ts` e `frontend/src/shared/api/problemDetail.ts`, além de utilitários decimais exatos (zero `Number`/float drift) e construtor canônico de rotas por `MarketType` (`CRYPTO -> /radar?symbol={symbol}`, `US_STOCK/ETF/INDEX -> /stocks/ticker/{symbol}`, `B3_STOCK -> /bubble?market=B3&symbol={symbol}`) em `frontend/src/shared/utils/decimalFormat.ts` e `frontend/src/shared/utils/quoteLink.ts`
- [X] T025 [P] Implementar biblioteca de componentes compartilhados `DESIGN.md` em `frontend/src/shared/components/` (`NonAdvisoryNotice.tsx`, `StaleDataBadge.tsx` com `StatusMark-TS-TW`, `MarketSessionBadge.tsx`, `ProblemDetailAlert.tsx` com `error-state-shake`, `SafeExternalLink.tsx` validando `https://` + `rel="noopener noreferrer"`, `DataTable.tsx` TanStack Table `8.21.3` com `icon-swap`, `KpiStatRow.tsx` com `skeleton-reveal`, `TradingViewChart.tsx` Lightweight Charts `5.3.0` `addSeries` — zero `dangerouslySetInnerHTML`, zero violeta, 7 estados completos)
- [X] T026 Criar testes arquiteturais e fundacionais de `shared` em `backend/src/test/java/com/cryptostocks/ArchitectureModularityTest.java` (`ApplicationModules.verify()` + ArchUnit validando pureza de `domain`, ausência de `double`/`float`, ausência de `@Entity` em controllers, ausência de `@Autowired` em campos e grafo acíclico), `backend/src/test/java/com/cryptostocks/shared/SharedSecurityHardeningTest.java` (headers OWASP, CORS allowlist, Actuator bloqueado, Bucket4j `429`, SSRF/DNS-rebinding, OWASP Sanitizer XSS/Log Injection) e `backend/src/test/java/com/cryptostocks/shared/SharedRlsTestcontainersIT.java` (Testcontainers `timescale/timescaledb:2.31.2-pg18` + Flyway `V001`–`V006` e `V070`–`V073` + prova real de `FORCE ROW LEVEL SECURITY` sob `app_user` usando `sh_current_owner_id()` e verificação de ausência de `sh_market_quotes`/`sh_ohlcv_candles`)

**Checkpoint**: Fundação `shared`, migrações `V001`–`V006` + `V070`–`V073`, segurança OWASP ASVS, RLS sob `app_user` e design system `DESIGN.md` validados — implementação das User Stories de `007` (e dos módulos `001`–`006`) liberada.

---

## Phase 3: User Story 1 - Navegação Unificada, Acesso Aberto Irrestrito e Experiência Responsiva (Priority: P1) 🎯 MVP

**Goal**: Entregar o Shell Global Unificado da plataforma **BitKryn** com abertura direta no **Portfólio** (`/portfolio`) sem login ou limites, barra de navegação responsiva Desktop/Mobile (incluindo dropdown `Monitor → Alertas / Notícias / Money Flow / Topo Hunter`), persistência de preferências globais com moeda padrão `USD` (0% redirecionamento acidental para `BRL`) via `CurrencyPreferencePort` (DIP) e postura universal estritamente informativa.

**Independent Test**: Abrir a plataforma em desktop (`1440×900`) e mobile (`390×844` retrato / `844×390` paisagem), validar abertura imediata em `/portfolio` sem telas de bloqueio, percorrer todos os módulos e submenus (`Money Flow` e `Topo Hunter` exibindo banner informativo futuro sem erro), alterar a moeda (`USD`/`BRL`/`EUR`), recarregar confirmando persistência em `pl_global_preference` com RLS e confirmar postura não-consultiva universal.

### Tests for User Story 1 ⚠️

> **NOTE: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação**

- [X] T027 [P] [US1] Criar teste unitário de domínio `QuotePairPolicyTest.java` em `backend/src/test/java/com/cryptostocks/platform/domain/preference/QuotePairPolicyTest.java` cobrindo moeda padrão `USD`, 0% redirecionamento acidental para `BRL` (ex.: `POPCAT`), uso de par compatível quando configurado explicitamente (`BTC/BRL`, `PETR4/BRL`) e fallback determinístico para `USD` com `pairNoticePtBr`
- [X] T028 [P] [US1] Criar teste de contrato MockMvc `PlatformNavigationAndPreferencesContractTest.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/in/web/PlatformNavigationAndPreferencesContractTest.java` validando `GET /api/v1/platform/navigation`, `GET /api/v1/platform/preferences`, `PUT /api/v1/platform/preferences` (incluindo rejeição `@Valid` RFC 9457 `400`/`422` para moeda/fuso inválido, `defaultLandingRoute: "/portfolio"`, `unrestrictedOpenAccess: true` e `universalNonAdvisoryNotice`)
- [X] T029 [P] [US1] Criar teste de integração real Testcontainers `GlobalPreferenceRlsIT.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/out/persistence/GlobalPreferenceRlsIT.java` validando criação idempotente limpa em `USD`/`PORTFOLIO`, controle otimista (`@Version`), publicação de `PreferencesUpdatedEvent` no Outbox e isolamento `FORCE ROW LEVEL SECURITY` em `pl_global_preference` sob `app_user` entre dois `owner_id`
- [X] T030 [P] [US1] Criar testes frontend Vitest em `frontend/src/app/__tests__/AppShellAndCurrency.test.tsx` validando abertura imediata em `/portfolio` sem credenciais, destaque do módulo ativo, submenus `Monitor` (`Notícias`, `Money Flow`, `Topo Hunter`), navegação responsiva (`MobileNavDrawer`), persistência de `CurrencyContext` (`USD` padrão, 0% `BRL` redirect) e exibição de `GlobalNonAdvisoryFooter`

### Implementation for User Story 1

- [X] T031 [P] [US1] Implementar modelos puros de domínio em `backend/src/main/java/com/cryptostocks/platform/domain/preference/GlobalPreference.java` e `backend/src/main/java/com/cryptostocks/platform/domain/preference/QuotePairPolicy.java` (Java puro, zero Spring/JPA), aplicando as regras de `data-model.md` para `pl_global_preference.owner_id`, `pl_global_preference.preferred_currency`, `pl_global_preference.last_active_module`, `pl_global_preference.display_timezone`, `pl_global_preference.version`, `pl_global_preference.created_at` e `pl_global_preference.updated_at`
- [X] T032 [P] [US1] Implementar API nomeada pública em `backend/src/main/java/com/cryptostocks/platform/api/PlatformPreferenceApi.java` e `backend/src/main/java/com/cryptostocks/platform/api/PlatformNavigationApi.java` (`@NamedInterface("api")`), e definir portas hexagonais em `backend/src/main/java/com/cryptostocks/platform/application/port/in/` (`GetNavigationUseCase.java`, `ManagePreferencesUseCase.java`) e `backend/src/main/java/com/cryptostocks/platform/application/port/out/GlobalPreferenceRepositoryPort.java` conforme `contracts/modulith-api.md`
- [X] T033 [P] [US1] Implementar adaptador de persistência JPA em `backend/src/main/java/com/cryptostocks/platform/adapter/out/persistence/` (`NavigationModuleJpaEntity.java`, `NavigationModuleJpaRepository.java`, `GlobalPreferenceJpaEntity.java`, `GlobalPreferenceJpaRepository.java`, `GlobalPreferencePersistenceAdapter.java`) mapeando exatamente os campos restritos de `data-model.md` (`pl_navigation_module.module_key`, `pl_navigation_module.parent_key`, `pl_navigation_module.label_pt_br`, `pl_navigation_module.route_path`, `pl_navigation_module.display_order`, `pl_navigation_module.is_default_landing`, `pl_navigation_module.availability_status`, `pl_navigation_module.future_notice_pt_br`; `pl_global_preference.owner_id`, `pl_global_preference.preferred_currency`, `pl_global_preference.last_active_module`, `pl_global_preference.display_timezone`, `pl_global_preference.version`, `pl_global_preference.created_at`, `pl_global_preference.updated_at`)
- [X] T034 [US1] Implementar serviços de aplicação em `backend/src/main/java/com/cryptostocks/platform/application/service/NavigationService.java` (`@Transactional(readOnly = true)`) e `backend/src/main/java/com/cryptostocks/platform/application/service/GlobalPreferenceService.java` (implementando `ManagePreferencesUseCase`, `PlatformPreferenceApi` e `CurrencyPreferencePort` incluindo `updatePreferredCurrency(CurrencyCode)` via DIP, validando `display_timezone` em `ZoneId.getAvailableZoneIds()`, criando default idempotente `USD`/`PORTFOLIO` em ambiente limpo e publicando `PreferencesUpdatedEvent`)
- [X] T035 [US1] Implementar `backend/src/main/java/com/cryptostocks/platform/adapter/in/web/PlatformController.java` e record DTOs imutáveis (`PlatformNavigationResponse`, `NavigationItem`, `GlobalPreferencesResponse`, `UpdateGlobalPreferencesRequest` com `@Valid`) cobrindo `GET /api/v1/platform/navigation`, `GET /api/v1/platform/preferences` e `PUT /api/v1/platform/preferences` (`contracts/openapi.yaml`)
- [X] T036 [P] [US1] Implementar providers globais frontend em `frontend/src/app/providers/QueryProvider.tsx`, `frontend/src/app/providers/ThemeProvider.tsx` (Dark Obsidian padrão / Light Porcelain `[data-theme="light"]`) e `frontend/src/app/providers/CurrencyContext.tsx` (sincronizado com `/api/v1/platform/preferences`, `USD` padrão sem inferência de `navigator.language`, aviso discreto em ambiente com armazenamento local restrito)
- [X] T037 [US1] Implementar Shell Global responsivo e rotas em `frontend/src/app/layout/` (`AppShell.tsx`, `TopNavBar.tsx` 100% opaca sem `backdrop-blur` + skip-link acessível, `MonitorDropdown.tsx` via Portal + `menu-dropdown`, `MobileNavDrawer.tsx` com `panel-reveal` e alvos `>= 44×44px`, `CurrencySelector.tsx`, `GlobalNonAdvisoryFooter.tsx`), `frontend/src/app/pages/FutureExtensionBannerPage.tsx` (`Money Flow` e `Topo Hunter`) e `frontend/src/app/router.tsx` (rota `/` → `/portfolio` e rotas lazy dos 7 módulos e submenus)

**Checkpoint**: User Story 1 (MVP) 100% funcional, navegável em desktop/mobile e validável de forma independente.

---

## Phase 4: User Story 2 - Inteligência Social com Consistência de Moeda e Resiliência Regional (Priority: P2)

**Goal**: Entregar o módulo **Social** (`/social`) alimentado exclusivamente por fontes públicas gratuitas em ciclo consolidado de 30 minutos (Bluesky Public AppView a cada 30 min + CoinGecko `/api/v3/search/trending` em cache de `60 min` [`720 req/mês`, orçamento global `< 80%`] + Reddit OAuth2 opcional `DISABLED`), com ranking ordenável/buscável, lista de influenciadores públicos por ativo, links gráficos preservando estritamente a moeda configurada (`USD` padrão, 0% `BRL`) e degradação parcial graciosa para bloqueio regional/acesso pago do X/Twitter.

**Independent Test**: Abrir `/social`, ordenar e pesquisar criptoativos (ex.: `POPCAT`, `DOGE`, `SUI`), inspecionar influenciadores públicos no drawer de detalhe, verificar que todos os cliques abrem o gráfico em `?quote=USD` (ou fallback explícito `USD` com aviso quando `BRL` selecionado para ativo sem par líquido) e validar o banner isolado de indisponibilidade parcial de `X_TWITTER` com botão `Tentar novamente` sem quebrar o ranking nem outros módulos.

### Tests for User Story 2 ⚠️

> **NOTE: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação**

- [X] T038 [P] [US2] Criar teste unitário de domínio `EngagementScoreCalculatorTest.java` em `backend/src/test/java/com/cryptostocks/platform/domain/social/EngagementScoreCalculatorTest.java` verificando cálculo determinístico em `BigDecimal` (`NUMERIC(10,4)`), cálculo de `activityDeltaPct`, desempate de ranking e ausência total de `double`/`float`
- [X] T039 [P] [US2] Criar teste de contrato MockMvc `SocialControllerContractTest.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/in/web/SocialControllerContractTest.java` validando `GET /api/v1/social/ranking` (busca `q`, allowlist `sort`, paginação, `quoteNavigation` em `USD` sem redirect `BRL`), `GET /api/v1/social/assets/{symbol}` (`influencers` com `https://` + `404`), `GET /api/v1/social/sources/status` (`X_TWITTER` degradado) e `POST /api/v1/social/sources/refresh` (`200` e `429` Bucket4j)
- [X] T040 [P] [US2] Criar teste de integração real Testcontainers `SocialPersistenceAndDegradationIT.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/out/persistence/SocialPersistenceAndDegradationIT.java` validando persistência em `pl_social_source_status`/`pl_social_signal`/`pl_social_influencer`, cache de `60 min` no `CoinGeckoTrendingAdapter` (com retry cap máx. 1 e backoff adaptativo `60m -> 120m` em `429`), degradação isolada de `X_TWITTER` (`UNAVAILABLE_REGIONAL`/`UNAVAILABLE_PAID_ONLY`) preservando Bluesky operacional, *stale-while-revalidate* e publicação de `SocialCycleCompletedEvent`
- [X] T041 [P] [US2] Criar testes frontend Vitest em `frontend/src/features/social/__tests__/SocialRankingPage.test.tsx` validando busca/ordenação do ranking, abertura do drawer de influenciadores, preservação de `?quote=USD` (0% redirecionamento `BRL`), exibição isolada do `SourceDegradationBanner` com botão `Tentar novamente` e `NonAdvisoryNotice`

### Implementation for User Story 2

- [X] T042 [P] [US2] Implementar modelos puros de domínio e cálculo determinístico em `backend/src/main/java/com/cryptostocks/platform/domain/social/` (`SocialSignal.java`, `SocialInfluencer.java`, `SocialSourceStatus.java`, `EngagementScoreCalculator.java` em `BigDecimal`), respeitando as restrições de `data-model.md` para `pl_social_source_status.*`, `pl_social_signal.*` e `pl_social_influencer.*`
- [X] T043 [P] [US2] Definir portas hexagonais do módulo Social em `backend/src/main/java/com/cryptostocks/platform/application/port/in/QuerySocialUseCase.java` e `backend/src/main/java/com/cryptostocks/platform/application/port/out/` (`SocialRepositoryPort.java`, `SocialFeedProviderPort.java`)
- [X] T044 [P] [US2] Implementar adaptadores gratuitos de fontes sociais em `backend/src/main/java/com/cryptostocks/platform/adapter/out/social/` (`BlueskyPublicAdapter.java` em ciclo de 30 min via `SafeHttpClientPort`, `CoinGeckoTrendingAdapter.java` `/api/v3/search/trending` em cache Caffeine/Spring Cache de `60 min` [`720 req/mês`, `7,2%`] com Resilience4j retry cap máx. 1 e backoff adaptativo `60m -> 120m` em `429`, `RedditOptionalOAuthAdapter.java` opcional `DISABLED` sem credenciais e `XTwitterDegradedStatusAdapter.java` reportando `UNAVAILABLE_PAID_ONLY`/`UNAVAILABLE_REGIONAL`)
- [X] T045 [P] [US2] Implementar persistência JPA de Social em `backend/src/main/java/com/cryptostocks/platform/adapter/out/persistence/` (`SocialSourceStatusJpaEntity.java`, `SocialSignalJpaEntity.java`, `SocialInfluencerJpaEntity.java`, Spring Data Repositories e `SocialPersistenceAdapter.java`) mapeando integralmente os campos restritos de `data-model.md` (`pl_social_source_status.source_code`, `pl_social_source_status.display_name`, `pl_social_source_status.source_tier`, `pl_social_source_status.availability_status`, `pl_social_source_status.is_degraded`, `pl_social_source_status.user_notice_pt_br`, `pl_social_source_status.last_success_at`, `pl_social_source_status.last_attempt_at`, `pl_social_source_status.next_retry_at`, `pl_social_source_status.updated_at`; `pl_social_signal.id`, `pl_social_signal.asset_symbol`, `pl_social_signal.asset_name`, `pl_social_signal.rank_position`, `pl_social_signal.mention_count`, `pl_social_signal.interaction_count`, `pl_social_signal.engagement_score`, `pl_social_signal.activity_delta_pct`, `pl_social_signal.trending_rank`, `pl_social_signal.contributing_sources`, `pl_social_signal.snapshot_at`, `pl_social_signal.stale`, `pl_social_signal.updated_at`; `pl_social_influencer.id`, `pl_social_influencer.signal_id`, `pl_social_influencer.asset_symbol`, `pl_social_influencer.source_network`, `pl_social_influencer.profile_handle`, `pl_social_influencer.display_name`, `pl_social_influencer.profile_url`, `pl_social_influencer.follower_count`, `pl_social_influencer.interaction_total`, `pl_social_influencer.mention_count`, `pl_social_influencer.relevance_score`, `pl_social_influencer.captured_at`)
- [X] T046 [US2] Implementar serviço de agregação e scheduler em `backend/src/main/java/com/cryptostocks/platform/application/service/SocialAggregationService.java` (coletas HTTP fora de `@Transactional`, sanitização OWASP de handles/nomes/URLs `https://`, *stale-while-revalidate*, resolução de par via `CurrencyPreferencePort` e publicação de `SocialCycleCompletedEvent`) e `backend/src/main/java/com/cryptostocks/platform/adapter/in/scheduler/SocialRefreshScheduler.java` (ciclo consolidado de 30 minutos)
- [X] T047 [US2] Implementar `backend/src/main/java/com/cryptostocks/platform/adapter/in/web/SocialController.java` e record DTOs (`SocialRankingPageResponse`, `SocialSignalSummary`, `SocialAssetDetailResponse`, `SocialInfluencerItem`, `SocialSourcesStatusResponse`, `SocialSourceStatusItem`, `QuoteNavigationTarget`) atendendo os 4 endpoints `/api/v1/social/**` com `SortWhitelistResolver` (`contracts/openapi.yaml`)
- [X] T048 [US2] Implementar interface do módulo Social em `frontend/src/features/social/` (`SocialRankingPage.tsx`, `AssetSocialDetailDrawer.tsx` com `panel-reveal`, `InfluencerList.tsx` com `SafeExternalLink`, `SourceDegradationBanner.tsx` isolado com `banner-stacking` e botão `Tentar novamente`, busca com `input-clear-dissolve`, tabela `DataTable`, navegação preservando `?quote=<resolvedCurrency>` via `CurrencyContext` e `NonAdvisoryNotice`)

**Checkpoint**: User Stories 1 e 2 funcionais e testáveis de forma independente.

---

## Phase 5: User Story 3 - Central de Notícias de Mercado (Priority: P2)

**Goal**: Entregar a central curada de **Notícias** acessível em `Monitor → Notícias` (`/monitor/news`) ingerindo exclusivamente o **feed unificado macro & cripto** (`pl_news_item`: Finnhub `/news?category=general,crypto` + RSS/Atom direto cripto/macro anti-XXE a cada 30 min — **zero sobreposição** com `st_stock_news` de `004`), com filtros combinados por ativo/tema, limpeza rápida, estado vazio orientativo, links de ativos citados preservando moeda global (`USD` padrão) e preservação *stale-while-revalidate* com atualização manual.

**Independent Test**: Acessar `Monitor → Notícias`, validar feed ordenado por recência com metadados e ativos citados, aplicar filtros combinados por ativo e categoria (confirmando resposta `<= 2s`), testar busca sem resultado e botão `Limpar filtros`, clicar em ativo citado confirmando preservação de `USD` (0% `BRL`), confirmar sinalização de link externo e validar preservação das notícias anteriores com `asOf` + botão de atualização manual diante de falha simulada do provedor.

### Tests for User Story 3 ⚠️

> **NOTE: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação**

- [X] T049 [P] [US3] Criar teste unitário de segurança e domínio `XxeHardenedRssAndNewsExtractionTest.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/out/news/XxeHardenedRssAndNewsExtractionTest.java` validando bloqueio absoluto de payloads XXE / *billion laughs*, deduplicação `SHA-256` (`url_hash`), sanitização OWASP anti-XSS em títulos/resumos, rejeição de URLs `javascript:`/`data:` e extração determinística de ativos citados via `AssetDirectoryPort`
- [X] T050 [P] [US3] Criar teste de contrato MockMvc `NewsControllerContractTest.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/in/web/NewsControllerContractTest.java` validando `GET /api/v1/news` (filtros combinados `q` com acentuação PT-BR, `symbol`, `category`, paginação, estado vazio `200`, `stale=true` + `asOf`, `quoteNavigation` em `USD` sem redirect `BRL`), `GET /api/v1/news/{id}` (`200`/`404`) e `POST /api/v1/news/refresh` (`200` e `429` Bucket4j)
- [X] T051 [P] [US3] Criar teste de integração real Testcontainers `MarketNewsPersistenceIT.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/out/persistence/MarketNewsPersistenceIT.java` validando deduplicação por `pl_news_item.url_hash`, consulta indexada por ativo (`idx_pl_news_mention_symbol`) e categoria (GIN `idx_pl_news_item_categories`) em `<= 2s`, preservação de notícias anteriores em indisponibilidade do provedor e publicação de `NewsCycleCompletedEvent`
- [X] T052 [P] [US3] Criar testes frontend Vitest em `frontend/src/features/news/__tests__/NewsFeedPage.test.tsx` validando filtros combinados por ativo e categoria, ação `Limpar filtros`, estado vazio orientativo (`EmptyNewsState`), cliques em ativos citados preservando `USD` (0% `BRL`), sinalização explícita de fonte externa (`SafeExternalLink`), aviso discreto `stale` com recarga manual e `NonAdvisoryNotice`

### Implementation for User Story 3

- [X] T053 [P] [US3] Implementar modelos puros de domínio de Notícias em `backend/src/main/java/com/cryptostocks/platform/domain/news/` (`MarketNewsItem.java`, `CitedAsset.java`, `NewsCategory.java`), respeitando as restrições de `data-model.md` para `pl_news_item.*` e `pl_news_asset_mention.*`
- [X] T054 [P] [US3] Definir portas hexagonais da central de Notícias em `backend/src/main/java/com/cryptostocks/platform/application/port/in/QueryNewsUseCase.java` e `backend/src/main/java/com/cryptostocks/platform/application/port/out/` (`NewsRepositoryPort.java`, `NewsFeedProviderPort.java`)
- [X] T055 [P] [US3] Implementar coletores gratuitos exclusivos do feed unificado macro & cripto (sem sobrepor `st_stock_news` de `004`) em `backend/src/main/java/com/cryptostocks/platform/adapter/out/news/FinnhubNewsAdapter.java` (`/news?category=general,crypto` apenas — nunca `/company-news`) e `backend/src/main/java/com/cryptostocks/platform/adapter/out/news/XxeHardenedRssAtomAdapter.java` (publishers cripto/macro com `ETag`/`If-Modified-Since` via `SafeHttpClientPort`, `disallow-doctype-decl=true` e entidades externas/DTD desabilitadas, zero SEC EDGAR 8-K)
- [X] T056 [P] [US3] Implementar persistência JPA de Notícias em `backend/src/main/java/com/cryptostocks/platform/adapter/out/persistence/` (`NewsItemJpaEntity.java`, `NewsAssetMentionJpaEntity.java`, `NewsItemJpaRepository.java`, `NewsPersistenceAdapter.java`) mapeando integralmente os campos restritos de `data-model.md` (`pl_news_item.id`, `pl_news_item.canonical_url`, `pl_news_item.url_hash`, `pl_news_item.title`, `pl_news_item.summary`, `pl_news_item.source_name`, `pl_news_item.source_host`, `pl_news_item.categories`, `pl_news_item.language`, `pl_news_item.published_at`, `pl_news_item.fetched_at`; `pl_news_asset_mention.news_id`, `pl_news_asset_mention.asset_symbol`, `pl_news_asset_mention.market_type`, `pl_news_asset_mention.display_label`)
- [X] T057 [US3] Implementar serviço e scheduler da central de Notícias em `backend/src/main/java/com/cryptostocks/platform/application/service/MarketNewsService.java` (coletas HTTP fora de `@Transactional`, deduplicação `SHA-256`, sanitização OWASP de `title`/`summary`/`canonical_url`, associação de ativos via `AssetDirectoryPort`, resolução de par via `CurrencyPreferencePort`, *stale-while-revalidate* com `asOf` e publicação de `NewsCycleCompletedEvent`) e `backend/src/main/java/com/cryptostocks/platform/adapter/in/scheduler/NewsRefreshScheduler.java` (30 minutos)
- [X] T058 [US3] Implementar `backend/src/main/java/com/cryptostocks/platform/adapter/in/web/NewsController.java` e record DTOs (`NewsPageResponse`, `NewsItemResponse`, `NewsAssetMention`, `NewsRefreshStatusResponse`) cobrindo `GET /api/v1/news`, `GET /api/v1/news/{id}` e `POST /api/v1/news/refresh` (`contracts/openapi.yaml`)
- [X] T059 [US3] Implementar interface `Monitor → Notícias` em `frontend/src/features/news/` (`NewsFeedPage.tsx`, `NewsFilterBar.tsx` com `input-clear-dissolve`, chips `flex-wrap` e `Limpar filtros`, `NewsCard.tsx` com tags de ativos clicáveis preservando moeda global `USD` e `SafeExternalLink`, `EmptyNewsState.tsx`, suporte opcional a `AnimatedList-TS-TW` com ícones `lucide-react`, `StaleDataBadge` + atualização manual e `NonAdvisoryNotice`)

**Checkpoint**: User Stories 1, 2 e 3 funcionais e testáveis de forma independente.

---

## Phase 6: User Story 4 - Deep Chart: Análise Técnica Automatizada Sob Demanda por Imagem (Priority: P3)

**Goal**: Entregar o módulo **Deep Chart** (`/deep-chart`) com pipeline de segurança de upload em 4 estágios (`<= 10 MB`, *magic bytes* + Apache Tika `4.2.0` bloqueando SVG/HTML/PDF/poliglotas, guarda anti-bomb `<= 16 MP`, re-codificação limpa TwelveMonkeys `3.14.0` sem EXIF/XMP/IPTC e storage isolado fora do webroot por UUID), inferência multimodal sob demanda via `AiAnalysisPort` (Gemini Free Vision / Ollama Local fora de `@Transactional`), leitura parcial transparente sem eixo de preços, aviso amigável `503` com `QuotaRetryBanner` preservando pré-visualização, `NonAdvisoryNotice` inseparável, estado vazio com backdrop contido `DotGrid-TS-TW` e histórico recente persistido por `owner_id` + RLS com exclusão individual.

**Independent Test**: Enviar capturas legíveis de gráficos cripto e ação (`<= 10 MB`) validando leitura estruturada + ausência de EXIF na imagem servida; enviar gráfico sem escala de preços validando `COMPLETED_PARTIAL_NO_SCALE`; submeter bateria de arquivos inválidos (`> 10 MB` `413`, SVG/poliglota `415`, `> 16 MP`/não-gráfico/borrado `422`, 4ª req/min `429`); simular cota IA esgotada (`503`) validando preservação da pré-visualização e conclusão via `/retry`; recarregar validando histórico por `owner_id` e excluir individualmente (`204` + remoção física em disco).

### Tests for User Story 4 ⚠️

> **NOTE: Escrever estes testes PRIMEIRO e garantir que FALHEM antes da implementação**

- [X] T060 [P] [US4] Criar testes unitários de domínio e segurança de imagem em `backend/src/test/java/com/cryptostocks/platform/domain/deepchart/NonAdvisoryPolicyGuardTest.java` (bloqueio/neutralização de linguagem prescritiva de compra/venda e garantia de `nonAdvisoryDisclaimer` obrigatório) e `backend/src/test/java/com/cryptostocks/platform/adapter/out/storage/FourStageImageSecurityPipelineTest.java` (magic bytes + Tika `4.2.0`, bloqueio SVG/HTML/PDF/poliglota, anti-bomb `> 16 MP` e `< 100×100`, re-codificação TwelveMonkeys `3.14.0` removendo 100% EXIF/XMP/IPTC e heurística de nitidez)
- [X] T061 [P] [US4] Criar teste de contrato e segurança MockMvc `DeepChartControllerContractTest.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/in/web/DeepChartControllerContractTest.java` cobrindo `POST /api/v1/deep-chart/analyses` (`201` completo, `201` `COMPLETED_PARTIAL_NO_SCALE`, `413` `> 10 MB`, `415` SVG/poliglota, `422` `> 16 MP`/não-gráfico/ilegível, `429` Bucket4j `3 req/min`, `503` `AI_QUOTA_EXCEEDED` com `Retry-After` + extensões `analysisId`/`retryable`/`retryAfterSeconds`), `POST /api/v1/deep-chart/analyses/{id}/retry` (`200`/`409`/`503`), `GET /api/v1/deep-chart/analyses`, `GET /api/v1/deep-chart/analyses/{id}`, `GET /api/v1/deep-chart/analyses/{id}/image` (`X-Content-Type-Options: nosniff`, sem EXIF) e `DELETE /api/v1/deep-chart/analyses/{id}` (`204` e `404` subsequente)
- [X] T062 [P] [US4] Criar teste de integração real Testcontainers `DeepChartPersistenceRlsIT.java` em `backend/src/test/java/com/cryptostocks/platform/adapter/out/persistence/DeepChartPersistenceRlsIT.java` validando `FORCE ROW LEVEL SECURITY` em `pl_deep_chart_analysis` sob `app_user` entre dois `owner_id`, execução de IA fora de `@Transactional` (transações curtas), preservação do arquivo em disco em `FAILED_AI_QUOTA` e remoção síncrona de registro + arquivo em `DELETE` e rejeições `422`
- [X] T063 [P] [US4] Criar testes frontend Vitest em `frontend/src/features/deep-chart/__tests__/DeepChartPage.test.tsx` validando pré-validação de formato/tamanho (`PNG`/`JPEG`/`WebP` `<= 10 MB`, bloqueio SVG), estado vazio com `DotGrid-TS-TW` sob `prefers-reduced-motion`, pré-visualização + `thinking-states`, leitura completa e parcial (`PartialScaleNotice`), preservação da pré-visualização em `503`/`429` (`QuotaRetryBanner` + `Tentar novamente`), `NonAdvisoryNotice` inseparável e histórico com nova análise e exclusão individual

### Implementation for User Story 4

- [X] T064 [P] [US4] Implementar modelos e guardrails puros de domínio em `backend/src/main/java/com/cryptostocks/platform/domain/deepchart/` (`DeepChartAnalysis.java`, `DeepChartStatus.java`, `ChartReading.java` com `BigDecimal` para `supportRegions`/`resistanceRegions`, `NonAdvisoryPolicyGuard.java`), aplicando as definições de `data-model.md` para `pl_deep_chart_analysis.*`
- [X] T065 [P] [US4] Definir portas hexagonais do Deep Chart em `backend/src/main/java/com/cryptostocks/platform/application/port/in/` (`AnalyzeDeepChartUseCase.java`, `ManageDeepChartHistoryUseCase.java`) e `backend/src/main/java/com/cryptostocks/platform/application/port/out/` (`DeepChartRepositoryPort.java`, `ChartImageSanitizerPort.java`, `ChartImageStoragePort.java`)
- [X] T066 [P] [US4] Implementar pipeline seguro de upload em 4 estágios e armazenamento isolado em `backend/src/main/java/com/cryptostocks/platform/adapter/out/storage/FourStageImageSecurityPipeline.java` (Estágio 1: magic bytes + Apache Tika `4.2.0` + varredura anti-SVG/HTML/PDF/poliglota; Estágio 2: dimensões via `ImageReader` `100..4096px`, `<= 16 MP`; Estágio 3: TwelveMonkeys `3.14.0` para `BufferedImage.TYPE_INT_RGB`, redimensionamento máx. `2048px` com revalidação pós-redimensionamento `width >= 100 && height >= 100` retornando `422 INVALID_IMAGE_CONTENT`, re-codificação limpa PNG/JPEG sem EXIF/XMP/IPTC e heurística de nitidez sem `double`/`float`) e `backend/src/main/java/com/cryptostocks/platform/adapter/out/storage/LocalIsolatedChartStorageAdapter.java` (Estágio 4: `APP_DEEP_CHART_STORAGE_DIR/{owner_id}/{sanitized_image_key}.png`, UUID do servidor anti-Path Traversal e exclusão física síncrona)
- [X] T067 [P] [US4] Implementar persistência JPA do Deep Chart em `backend/src/main/java/com/cryptostocks/platform/adapter/out/persistence/` (`DeepChartAnalysisJpaEntity.java`, `DeepChartAnalysisJpaRepository.java`, `DeepChartPersistenceAdapter.java`) mapeando integralmente os campos restritos de `data-model.md` (`pl_deep_chart_analysis.id`, `pl_deep_chart_analysis.owner_id`, `pl_deep_chart_analysis.status`, `pl_deep_chart_analysis.sanitized_image_key`, `pl_deep_chart_analysis.detected_original_mime`, `pl_deep_chart_analysis.sanitized_mime_type`, `pl_deep_chart_analysis.sanitized_size_bytes`, `pl_deep_chart_analysis.image_width`, `pl_deep_chart_analysis.image_height`, `pl_deep_chart_analysis.market_hint`, `pl_deep_chart_analysis.detected_symbol`, `pl_deep_chart_analysis.detected_timeframe`, `pl_deep_chart_analysis.price_scale_detected`, `pl_deep_chart_analysis.predominant_trend`, `pl_deep_chart_analysis.observed_patterns`, `pl_deep_chart_analysis.support_regions`, `pl_deep_chart_analysis.resistance_regions`, `pl_deep_chart_analysis.technical_summary`, `pl_deep_chart_analysis.partial_scale_notice`, `pl_deep_chart_analysis.failure_code`, `pl_deep_chart_analysis.failure_guidance`, `pl_deep_chart_analysis.non_advisory_disclaimer`, `pl_deep_chart_analysis.ai_provider_used`, `pl_deep_chart_analysis.ai_model_used`, `pl_deep_chart_analysis.processing_duration_ms`, `pl_deep_chart_analysis.created_at`, `pl_deep_chart_analysis.updated_at`)
- [X] T068 [US4] Implementar orquestração em `backend/src/main/java/com/cryptostocks/platform/application/service/DeepChartAnalysisService.java` executando a máquina de estados de `data-model.md` em duas transações curtas (Tx1 persiste `PROCESSING` após Estágios 1–4; chamada `AiAnalysisPort.analyzeChartImage(...)` FORA de `@Transactional`; Tx2 grava `COMPLETED` / `COMPLETED_PARTIAL_NO_SCALE` / `FAILED_AI_QUOTA` / `FAILED_PROVIDER` ou remove registro + arquivo em `REJECTED_NOT_CHART` / `REJECTED_UNREADABLE` retornando `422`), aplicando `NonAdvisoryPolicyGuard`, fluxo `/retry` sobre imagem preservada e exclusão individual de histórico + arquivo
- [X] T069 [US4] Implementar `backend/src/main/java/com/cryptostocks/platform/adapter/in/web/DeepChartController.java` e record DTOs (`DeepChartAnalysisResponse`, `DeepChartHistoryPageResponse`, `ObservedPatternItem`, `PriceRegionItem`) cobrindo todos os 6 endpoints `/api/v1/deep-chart/analyses/**`, com `X-Content-Type-Options: nosniff` e `Content-Disposition: inline` em `/image` (`contracts/openapi.yaml`)
- [X] T070 [US4] Implementar interface do módulo Deep Chart em `frontend/src/features/deep-chart/` (`DeepChartPage.tsx`, `SecureChartUploader.tsx` com dropzone `<= 10 MB`, `GlareHover-TS-TW` e backdrop lazy `DotGrid-TS-TW` estritamente no estado vazio — mantendo `Beams-TS-TW` restrito ao Hero de Landing conforme `DESIGN.md` e jamais atrás de tabelas/gráficos/formulários —, `AnalysisResultPanel.tsx` em superfície neutra + selo Ice Cyan `Leitura IA` + `thinking-states`/`streaming-text` + `NonAdvisoryNotice` inseparável, `PartialScaleNotice.tsx`, `QuotaRetryBanner.tsx` preservando pré-visualização em `503`/`429` e `AnalysisHistoryList.tsx` em drawer `panel-reveal` com ação de nova análise e exclusão individual)

**Checkpoint**: Todas as 4 User Stories de `007` (Shell & Preferências, Social, Notícias e Deep Chart) completas e independentemente testáveis.

---

## Phase 7: Polish & Cross-Cutting Concerns (Auditoria Visual `DESIGN.md`, Supply Chain e Quickstart)

**Purpose**: Polimento transversal, auditoria de acabamento e segurança estática, verificação de supply chain (`G7`) e validação ponta a ponta de [quickstart.md](quickstart.md).

- [X] T071 [P] Criar fixtures de imagens de teste (`btc-1d-valid.png`, `eth-no-price-axis.png`, `fake-svg-as-png.png`, `exif-payload.jpg`) em `backend/src/test/resources/fixtures/` e teste de auditoria estática frontend em `frontend/src/shared/__tests__/DesignAndSecurityGuard.test.ts` verificando zero violeta (`OKLCH 270°–330°`), zero `dangerouslySetInnerHTML`, zero GSAP/Hugeicons vazados, zero emojis como ícone e zero segredos em `VITE_*`
- [X] T072 [P] Executar passagem de polimento óptico (`DESIGN.md` / `impeccable`: 7 estados interativos completos, contraste WCAG 2.1 AA em Dark Obsidian e Light Porcelain, `prefers-reduced-motion`, atalho `ESC` em drawers/dropdowns e responsividade Desktop `1440×900` / Mobile `390×844` retrato e `844×390` paisagem) em `frontend/src/app/` e `frontend/src/features/{social,news,deep-chart}/`
- [ ] T073 Executar validação completa backend e Supply Chain em `backend/pom.xml` (`./mvnw verify`, `org.owasp:dependency-check-maven:13.0.0:check` e `org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom`) confirmando aprovação de `ApplicationModules.verify()`, `ArchUnit`, `Testcontainers` PG18 + RLS, `MockMvc`, zero CVEs críticos/altos e geração do SBOM `backend/target/bom.json`
- [X] T074 Executar validação completa frontend em `frontend/package.json` (`npx tsc --noEmit`, `npm run test`, `npm audit --audit-level=high`) e percorrer integralmente os 4 cenários funcionais e verificações OWASP ASVS de `specs/007-social-noticias-plataforma/quickstart.md`

---

## Dependencies & Execution Order

### Cross-Module Platform DAG (`007` Primeiro!)

```text
[007 Phase 1 + Phase 2: Monorepo + shared (V001–V006) + platform (V070–V073) + DESIGN.md]
        │
        ├──► [007 Phase 3: US1 AppShell + CurrencyPreferencePort (DIP)]  <── DESBLOQUEIA 001..006
        │       │
        │       ├──► 002 radar (rd_*, V020–V029, CryptoMarketDataPort)
        │       ├──► 004 stocks (st_*, V040–V049, UsStocksMarketDataPort)
        │       ├──► 007 US2 Social / US3 Notícias / US4 Deep Chart (em paralelo!)
        │       │
        │       └──► (após 002 e 004): 001 portfolio, 003 monitor, 005 bubble, 006 technicalanalysis
```

### Phase Dependencies (Interno a `007`)

- **Setup (Phase 1 — `T001`–`T009`)**: Sem dependências; inicia imediatamente. `T003`–`T009` executam em paralelo após `T001`.
- **Foundational (Phase 2 — `T010`–`T026`)**: Depende da Phase 1 — **BLOQUEIA** todas as User Stories de `007` e todos os demais módulos `001`–`006`.
  - Migrações `T011` → `T012` → `T013` → `T014` → `T015` são sequenciais pela ordem Flyway (`V001`→`V073`).
  - Blocos `T016`–`T025` podem executar amplamente em paralelo após `T010`/`T015`, convergindo em `T026`.
- **User Story 1 (Phase 3 — P1 MVP — `T027`–`T037`)**: Depende da Phase 2. Implementa `CurrencyPreferencePort` (DIP) e `AppShell`/`CurrencyContext`.
- **User Story 2 (Phase 4 — P2 — `T038`–`T048`)**: Depende da Phase 2 e do contrato `CurrencyPreferencePort` (entregue em US1/`T034` para integração end-to-end da resolução de moeda; domínio/adaptadores/testes unitários podem iniciar assim que Phase 2 concluir).
- **User Story 3 (Phase 5 — P2 — `T049`–`T059`)**: Mesma independência da US2 — pode rodar em paralelo com US2 e US4.
- **User Story 4 (Phase 6 — P3 — `T060`–`T070`)**: Depende apenas da Phase 2 (`AiAnalysisPort`, `OwnerContextPort`, `Bucket4jRateLimitFilter`, `V073`) — 100% paralelizável com US2 e US3.
- **Polish (Phase 7 — `T071`–`T074`)**: Depende da conclusão das User Stories desejadas (Phase 3–6).

### Within Each User Story

- Testes (`T027`–`T030`, `T038`–`T041`, `T049`–`T052`, `T060`–`T063`) são escritos **primeiro** e devem falhar antes da implementação.
- Ordem interna: Domínio puro (`domain/`) + Portas (`application/port/`) + Adaptadores de saída (`adapter/out/`) em paralelo → Serviço (`application/service/`) + Scheduler → Controller REST (`adapter/in/web/`) → UI React (`frontend/src/`).

---

## Parallel Examples

### Parallel Example: Phase 2 (Foundational `shared`)

```text
# Após T010 e T011–T015 (Flyway V001–V006 + V070–V073), disparar em paralelo:
- T016: Value Objects canônicos em backend/src/main/java/com/cryptostocks/shared/domain/
- T017: 8 portas + 4 eventos em backend/src/main/java/com/cryptostocks/shared/{port,event}/
- T018: GlobalProblemDetailHandler (RFC 9457) + SortWhitelistResolver
- T019: OwnerContextFilter (ScopedValue) + RlsJpaTransactionManager
- T020: SecurityConfig (Spring Security 7) + Bucket4jRateLimitFilter
- T021: OutboundUrlValidator + SafeOutboundHttpClient + OwaspTextSanitizerAdapter
- T022: Persistência compartilhada (sh_assets, sh_fx_rates, sh_data_source_status, sh_user_favorites)
- T023: CaffeineCacheConfig/RedisCacheConfig + RoutingAiAnalysisAdapter (Gemini/Ollama)
- T024: Cliente HTTP tipado OpenAPI + parser RFC 9457 + utilitários decimais em frontend/src/shared/{api,utils}/
- T025: Biblioteca de componentes compartilhados DESIGN.md em frontend/src/shared/components/
```

### Parallel Example: User Story 1 (MVP)

```text
# 1. Testes em paralelo (TDD):
- T027: QuotePairPolicyTest.java
- T028: PlatformNavigationAndPreferencesContractTest.java
- T029: GlobalPreferenceRlsIT.java
- T030: AppShellAndCurrency.test.tsx

# 2. Camadas independentes em paralelo:
- T031: GlobalPreference + QuotePairPolicy (domain)
- T032: PlatformPreferenceApi + PlatformNavigationApi + portas hexagonais
- T033: JPA entities + repositories (pl_navigation_module, pl_global_preference)
- T036: QueryProvider + ThemeProvider + CurrencyContext (frontend)
```

### Parallel Example: User Stories 2, 3 e 4 (Multi-Desenvolvedor / Swarm)

```text
# Após Phase 2 + T034 (CurrencyPreferencePort), três frentes trabalham em paralelo sem colisão de arquivos:
- Frente A (US2 Social):    T038–T048 em platform/{domain/social,adapter/out/social,...} + frontend/src/features/social/
- Frente B (US3 Notícias):  T049–T059 em platform/{domain/news,adapter/out/news,...} + frontend/src/features/news/
- Frente C (US4 Deep Chart): T060–T070 em platform/{domain/deepchart,adapter/out/storage,...} + frontend/src/features/deep-chart/
```

---

## Implementation Strategy

### 1. Cross-Module Foundation First (`007` como Pré-Requisito Global)

1. Concluir **Phase 1 (Setup)** + **Phase 2 (Foundational)** + **Phase 3 (US1 — MVP)**: entrega o monorepo executável, o núcleo `shared` (`V001`–`V006`), as migrações `platform` (`V070`–`V073`), `OwnerContextPort` + `FORCE ROW LEVEL SECURITY` sob `app_user`, Spring Security 7, `AiAnalysisPort`, `SafeHttpClientPort`, `TextSanitizerPort`, `FavoritePort`, `FxRatePort`, `AssetDirectoryPort`, `CurrencyPreferencePort` (DIP), `DESIGN.md` (`index.css`, `transitions.dev`, `reactbits.dev`) e o `AppShell` responsivo abrindo em `/portfolio` com `USD` padrão.
2. **STOP & VALIDATE (MVP Gate)**: executar `T026` + `T027`–`T030` confirmando 100% verde. A partir deste marco, os módulos `002 radar` e `004 stocks` (e posteriormente `001`, `003`, `005`, `006`) já podem ser implementados em paralelo sobre a fundação `shared` + `AppShell`.

### 2. Incremental Delivery (Dentro de `007`)

1. **Incremento 1 (MVP)**: Phase 1 + Phase 2 + Phase 3 (US1 — Shell Global, Navegação Responsiva, Preferências `USD` + RLS).
2. **Incremento 2**: Phase 4 (US2 — Inteligência Social `30m` + CoinGecko Trending `60m` + Degradação Regional X/Twitter).
3. **Incremento 3**: Phase 5 (US3 — Central Curada de Notícias Macro & Cripto anti-XXE sem sobrepor `004`).
4. **Incremento 4**: Phase 6 (US4 — Deep Chart com upload seguro em 4 estágios + IA multimodal gratuita/local + retry `503`).
5. **Incremento Final**: Phase 7 (Polish, auditoria visual `DESIGN.md`, OWASP Dependency-Check, SBOM CycloneDX e validação integral de `quickstart.md`).

---

## Summary & Verification Metrics

| Escopo / Fase | Quantidade de Tarefas | Tarefas Paralelizáveis (`[P]`) | Faixa de IDs |
|---|---|---|---|
| **Phase 1: Setup** | 9 | 7 | `T001`–`T009` |
| **Phase 2: Foundational (`shared` + `V001`–`V006` + `V070`–`V073`)** | 17 | 10 | `T010`–`T026` |
| **Phase 3: US1 — Navegação Unificada & Preferências (P1 🎯 MVP)** | 11 | 8 | `T027`–`T037` |
| **Phase 4: US2 — Inteligência Social (P2)** | 11 | 8 | `T038`–`T048` |
| **Phase 5: US3 — Central de Notícias (P2)** | 11 | 8 | `T049`–`T059` |
| **Phase 6: US4 — Deep Chart por Imagem (P3)** | 11 | 8 | `T060`–`T070` |
| **Phase 7: Polish & Cross-Cutting** | 4 | 2 | `T071`–`T074` |
| **Total** | **74** | **51** | **`T001`–`T074`** |

- **Conformidade de Formato**: 74/74 tarefas com `- [ ] T001..T074`, zero lacunas/duplicatas, `[USx]` restrito exclusivamente às Fases 3–6 e caminhos de arquivo exatos derivados de [plan.md](plan.md).
- **Cobertura de Restrições (`data-model.md`)**: 100% das 14 tabelas (`event_publication`, `sh_assets`, `sh_fx_rates`, `sh_fx_rate_history`, `sh_data_source_status`, `sh_user_favorites`, `pl_navigation_module`, `pl_global_preference`, `pl_social_source_status`, `pl_social_signal`, `pl_social_influencer`, `pl_news_item`, `pl_news_asset_mention`, `pl_deep_chart_analysis`) e todos os seus campos restritos possuem citação explícita `data-model.md` + `table.column` nas respectivas tarefas implementadoras.
