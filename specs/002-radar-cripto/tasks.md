# Tasks: Radar Cripto — Triagem Técnica Multi-Indicadores (`002-radar-cripto`)

**Input**: Documentos de design em `specs/002-radar-cripto/` (`spec.md`, `plan.md`, `data-model.md`, `research.md`, `quickstart.md`, `contracts/openapi.yaml`, `contracts/modulith-api.md`), `DESIGN.md` e `.specify/memory/constitution.md` (`G1`–`G8`).

**Prerequisites**:
- **Pré-requisito Upstream Obrigatório**: Fundação do núcleo compartilhado `shared` (`007` — `V001`–`V006`, `OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `SafeHttpClientPort`, `AssetDirectoryPort`, `TextSanitizerPort`, `Clock` UTC, `ProblemDetail` RFC 9457, `sh_user_favorites` com `owner_id` + RLS e Spring Security 7 + Bucket4j + cabeçalhos OWASP).
- **Módulo Spring Modulith**: `com.cryptostocks.radar` (`@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})`) expondo `@NamedInterface("api")` em `com.cryptostocks.radar.api`.
- **Faixa Flyway Reservada**: `V020`–`V029` (`V020`–`V024` utilizadas; `V025`–`V029` livres; pós-`V029` obrigatório usar sub-versões `V029_1__...`), prefixo exclusivo `rd_*`, `ddl-auto=validate`, zero `double`/`float`.
- **Orçamento Gratuito CoinGecko Demo**: `002 radar` limitado a `7.200 req/mês` (`72,0%`) dentro do orçamento consolidado da plataforma de `7.920 / 10.000 req/mês` (`79,2% < 80%`, somado aos `720 req/mês` de `007 platform`), com teto de retentativas Resilience4j + backoff adaptativo + fallback *keyless* de 30 min; Binance `< 3%` (`~2,01%–2,18%`, teto interno `4.500 wt/min`).

**Tests**: Incluídos conforme exigido pela Constituição (`Gate G7` — Pirâmide de Testes: JUnit 5/AssertJ `BigDecimal`, Testcontainers PG18/TimescaleDB + Flyway, `MockMvc` contrato/OWASP/SQLi/Bucket4j, WireMock degradação graciosa, Spring Modulith/ArchUnit e Vitest/`tsc --noEmit`).

**Organization**: Tarefas agrupadas por User Story em ordem exata de prioridade de `spec.md` (`US1` P1 → `US2` P1 → `US3` P2 → `US4` P2 → `US5` P3), permitindo implementação e validação independentes.

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Pode executar em paralelo (arquivos distintos, sem dependência de tarefa incompleta).
- **[Story]**: Rótulo obrigatório exclusivamente nas fases de User Story (`[US1]`..`[US5]`; ausente em Setup, Foundational e Polish).
- **Caminhos exatos**: Todas as tarefas referenciam arquivos concretos em `backend/src/...` e `frontend/src/...` conforme `plan.md`.
- **Citações de restrições**: Todo campo restrito de `data-model.md` é citado explicitamente como `data-model.md` (`tabela.coluna`) em sua(s) tarefa(s) de implementação.

---

## Phase 1: Setup (Infraestrutura Inicial do Módulo `radar`)

**Purpose**: Declarar o módulo Spring Modulith `radar`, configurar dependências backend/frontend, recipes de movimento `DESIGN.md` e parâmetros de resiliência/cache/cotas.

- [ ] T001 Declarar o módulo Spring Modulith `@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})` em `backend/src/main/java/com/cryptostocks/radar/package-info.java` e a interface pública `@NamedInterface("api")` em `backend/src/main/java/com/cryptostocks/radar/api/package-info.java` (assumindo kernel `shared` da fundação `007` já provisionado)
- [ ] T002 [P] Adicionar e alinhar dependências do módulo Radar (`org.ta4j:ta4j-core:0.29.0`, Resilience4j `2.4.0`, Caffeine `3.3.1`, WireMock e Testcontainers `2.0.5`) em `backend/pom.xml` garantindo ausência de bibliotecas proibidas
- [ ] T003 [P] Configurar propriedades do módulo `radar` (instâncias Resilience4j `binance`, `coingecko`, `alternativeme`, `yahoo-macro`, `fred-macro`, caches Caffeine `radar:macro`, `radar:query`, `radar:inline-chart`, `radar:quotes`, teto interno Binance `4.500 wt/min`, orçamento CoinGecko Demo `7.200 req/mês` dentro de `7.920/10.000 = 79,2% < 80%` com backoff adaptativo e modo *keyless* 30 min) em `backend/src/main/resources/application.yml`
- [ ] T004 [P] Garantir dependências frontend (`@tanstack/react-table@8.21.3`, `@tanstack/react-query@5.108.4`, `lightweight-charts@5.3.0`, `lucide-react@1.82.0`, `motion@14.14.0`, zero GSAP/Hugeicons) em `frontend/package.json` e registrar o registry `@react-bits` em `frontend/components.json`
- [ ] T005 [P] Instalar receitas CSS `transitions.dev` (`tabs-sliding`, `menu-dropdown`, `modal`, `panel-reveal`, `card-resize`, `skeleton-reveal`, `icon-swap`, `tooltip`, `toast`, `banner-stacking`, `input-clear-dissolve`, `checkbox-check`) em `frontend/src/shared/motion/` e componentes copy-owned `reactbits.dev` (`SpotlightCard-TS-TW`, `Counter-TS-TW`, `ClickSpark-TS-TW`, `StatusMark-TS-TW`) em `frontend/src/shared/components/reactbits/` conforme `DESIGN.md`

---

## Phase 2: Foundational (Pré-Requisitos Bloqueantes para Todas as User Stories)

**Purpose**: Esquema Flyway `V020`–`V024` com hipertabelas TimescaleDB, contratos públicos `com.cryptostocks.radar.api`, núcleo de domínio puro (`BigDecimal`), motor componível de filtros AND + whitelist anti-SQLi (`page`/`size`/`sort`), adaptadores de persistência/Ta4j/mercado gratuito, schedulers escalonados e shell base do frontend.

**⚠️ CRITICAL**: Nenhuma tarefa de User Story (`Phase 3+`) pode iniciar antes da conclusão integral desta fase.

### Migrações Flyway (`V020`–`V024`) & Esquema PostgreSQL 18 + TimescaleDB 2.31.2

- [ ] T006 Criar migração Flyway `backend/src/main/resources/db/migration/V020__radar_create_assets_and_cycles.sql` definindo `rd_asset` (com restrições canônicas de `data-model.md`: `rd_asset.symbol`, `rd_asset.name`, `rd_asset.coingecko_id`, `rd_asset.binance_symbol`, `rd_asset.is_stablecoin`, `rd_asset.market_cap_rank`, `rd_asset.market_cap_usd`, `rd_asset.current_price_usd`, `rd_asset.volume_24h_usd`, `rd_asset.price_change_pct_24h`, `rd_asset.price_decimal_places`, `rd_asset.in_top_250`, `rd_asset.quote_source`, `rd_asset.quote_as_of`, `rd_asset.updated_at` e índices `idx_rd_asset_active_rank`, `idx_rd_asset_name_lower`) e `rd_cycle_execution` (`data-model.md`: `rd_cycle_execution.cycle_id`, `rd_cycle_execution.started_at`, `rd_cycle_execution.completed_at`, `rd_cycle_execution.status`, `rd_cycle_execution.assets_processed`, `rd_cycle_execution.assets_degraded`, `rd_cycle_execution.binance_weight_used`, `rd_cycle_execution.as_of`, `rd_cycle_execution.error_summary`)
- [ ] T007 Criar migração Flyway `backend/src/main/resources/db/migration/V021__radar_create_ohlcv_hypertable.sql` definindo a hipertabela TimescaleDB `rd_ohlcv_candle` (`chunk_time_interval => INTERVAL '14 days'`, compressão colunar após `30 days` segmentada por `symbol, timeframe` e retenção escalonada) com restrições canônicas de `data-model.md`: `rd_ohlcv_candle.symbol`, `rd_ohlcv_candle.timeframe`, `rd_ohlcv_candle.open_time`, `rd_ohlcv_candle.close_time`, `rd_ohlcv_candle.open_price`, `rd_ohlcv_candle.high_price`, `rd_ohlcv_candle.low_price`, `rd_ohlcv_candle.close_price`, `rd_ohlcv_candle.volume_base`, `rd_ohlcv_candle.volume_quote_usd`, `rd_ohlcv_candle.is_closed`, `rd_ohlcv_candle.source`, `rd_ohlcv_candle.ingested_at`
- [ ] T008 Criar migração Flyway `backend/src/main/resources/db/migration/V022__radar_create_macro_indicators.sql` definindo `rd_macro_indicator` (pré-populada com 4 linhas iniciais `UNAVAILABLE`, restrições de `data-model.md`: `rd_macro_indicator.indicator_key`, `rd_macro_indicator.display_label`, `rd_macro_indicator.numeric_value`, `rd_macro_indicator.unit`, `rd_macro_indicator.classification`, `rd_macro_indicator.change_pct_24h`, `rd_macro_indicator.status`, `rd_macro_indicator.source_provider`, `rd_macro_indicator.source_as_of`, `rd_macro_indicator.last_attempt_at`, `rd_macro_indicator.last_error_code`) e a hipertabela `rd_macro_indicator_history` (`chunk_time_interval => INTERVAL '30 days'`, retenção `365 days`, `data-model.md`: `rd_macro_indicator_history.indicator_key`, `rd_macro_indicator_history.observed_at`, `rd_macro_indicator_history.numeric_value`, `rd_macro_indicator_history.classification`, `rd_macro_indicator_history.source_provider`)
- [ ] T009 Criar migração Flyway `backend/src/main/resources/db/migration/V023__radar_create_asset_snapshots.sql` definindo `rd_asset_snapshot` com todos os `CHECK` constraints de domínio, invariante SQL de Pivot Points (`S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3`), índices compostos (`idx_rd_snap_rank`, `idx_rd_snap_trend_short`, `idx_rd_snap_rsi_4h_1d`, `idx_rd_snap_attention`, `idx_rd_snap_macd`, `idx_rd_snap_supertrend`) e todas as colunas restritas de `data-model.md`: Bloco A (`rd_asset_snapshot.symbol`, `rd_asset_snapshot.cycle_id`, `rd_asset_snapshot.name`, `rd_asset_snapshot.is_stablecoin`, `rd_asset_snapshot.market_cap_rank`, `rd_asset_snapshot.current_price_usd`, `rd_asset_snapshot.market_cap_usd`, `rd_asset_snapshot.volume_24h_usd`, `rd_asset_snapshot.price_decimal_places`, `rd_asset_snapshot.data_status`, `rd_asset_snapshot.as_of`), Bloco B (`rd_asset_snapshot.btc_rel_1h`, `rd_asset_snapshot.btc_rel_1d`, `rd_asset_snapshot.btc_rel_7d`, `rd_asset_snapshot.btc_rel_30d`, `rd_asset_snapshot.btc_rel_120d`, `rd_asset_snapshot.price_change_1h_pct`, `rd_asset_snapshot.price_change_4h_pct`, `rd_asset_snapshot.perf_1d`, `rd_asset_snapshot.perf_1w`, `rd_asset_snapshot.perf_1m`, `rd_asset_snapshot.perf_3m`, `rd_asset_snapshot.perf_6m`, `rd_asset_snapshot.perf_1y`), Bloco C (`rd_asset_snapshot.trend_1h`, `rd_asset_snapshot.trend_1h_prev`, `rd_asset_snapshot.trend_1h_transition`, `rd_asset_snapshot.trend_short_term`, `rd_asset_snapshot.trend_medium_term`, `rd_asset_snapshot.trend_long_term`, `rd_asset_snapshot.trend_short_prev`, `rd_asset_snapshot.trend_medium_prev`, `rd_asset_snapshot.trend_long_prev`, `rd_asset_snapshot.trend_short_transition`, `rd_asset_snapshot.trend_medium_transition`, `rd_asset_snapshot.trend_long_transition`), Bloco D (`rd_asset_snapshot.rsi_1h`, `rd_asset_snapshot.rsi_ma_1h`, `rd_asset_snapshot.rsi_4h`, `rd_asset_snapshot.rsi_ma_4h`, `rd_asset_snapshot.rsi_1d`, `rd_asset_snapshot.rsi_ma_1d`, `rd_asset_snapshot.rsi_1w`, `rd_asset_snapshot.rsi_ma_1w`, `rd_asset_snapshot.rsi_1h_zone`, `rd_asset_snapshot.rsi_4h_zone`, `rd_asset_snapshot.rsi_1d_zone`, `rd_asset_snapshot.rsi_1w_zone`, `rd_asset_snapshot.stoch_fast_value`, `rd_asset_snapshot.stoch_slow_value`, `rd_asset_snapshot.stoch_fast_status`, `rd_asset_snapshot.stoch_slow_status`), Bloco E (`rd_asset_snapshot.supertrend_1h_dir`, `rd_asset_snapshot.supertrend_4h_dir`, `rd_asset_snapshot.supertrend_1d_dir`, `rd_asset_snapshot.supertrend_1w_dir`, `rd_asset_snapshot.supertrend_1h_flip_price`, `rd_asset_snapshot.supertrend_4h_flip_price`, `rd_asset_snapshot.supertrend_1d_flip_price`, `rd_asset_snapshot.supertrend_1w_flip_price`, `rd_asset_snapshot.daily_signed_change_pct`, `rd_asset_snapshot.daily_abs_change_pct`, `rd_asset_snapshot.avg_10d_abs_change_pct`, `rd_asset_snapshot.attention_volume_ratio`, `rd_asset_snapshot.attention_volume_triggered`, `rd_asset_snapshot.attention_volume_direction`, `rd_asset_snapshot.macd_line`, `rd_asset_snapshot.macd_signal_line`, `rd_asset_snapshot.macd_histogram`, `rd_asset_snapshot.macd_status`, `rd_asset_snapshot.bb_upper_price`, `rd_asset_snapshot.bb_middle_price`, `rd_asset_snapshot.bb_lower_price`, `rd_asset_snapshot.bb_upper_position`, `rd_asset_snapshot.bb_lower_position`) e Bloco F (`rd_asset_snapshot.sma_9_vs_12`, `rd_asset_snapshot.sma_9_vs_26`, `rd_asset_snapshot.sma_9_vs_50`, `rd_asset_snapshot.sma_9_vs_100`, `rd_asset_snapshot.ema_9_vs_12`, `rd_asset_snapshot.ema_9_vs_26`, `rd_asset_snapshot.ema_9_vs_50`, `rd_asset_snapshot.ema_9_vs_100`, `rd_asset_snapshot.ema_12_vs_50_1h`, `rd_asset_snapshot.ema_12_vs_50_4h`, `rd_asset_snapshot.ema_12_vs_50_1d`, `rd_asset_snapshot.pivot_point`, `rd_asset_snapshot.support_1`, `rd_asset_snapshot.support_2`, `rd_asset_snapshot.support_3`, `rd_asset_snapshot.resistance_1`, `rd_asset_snapshot.resistance_2`, `rd_asset_snapshot.resistance_3`)
- [ ] T010 Criar migração Flyway `backend/src/main/resources/db/migration/V024__radar_create_indicator_history_hypertable.sql` definindo a hipertabela TimescaleDB `rd_indicator_history` (`chunk_time_interval => INTERVAL '7 days'`, compressão após `14 days`, retenção `90 days`) com restrições canônicas de `data-model.md`: `rd_indicator_history.symbol`, `rd_indicator_history.recorded_at`, `rd_indicator_history.cycle_id`, `rd_indicator_history.current_price_usd`, `rd_indicator_history.trend_1h`, `rd_indicator_history.trend_short_term`, `rd_indicator_history.trend_medium_term`, `rd_indicator_history.trend_long_term`, `rd_indicator_history.supertrend_1h_dir`, `rd_indicator_history.supertrend_4h_dir`, `rd_indicator_history.supertrend_1d_dir`, `rd_indicator_history.supertrend_1w_dir`, `rd_indicator_history.macd_status`, `rd_indicator_history.rsi_4h`, `rd_indicator_history.rsi_1d`

### Contratos Públicos Spring Modulith (`com.cryptostocks.radar.api`)

- [ ] T011 [P] Criar enums e records públicos imutáveis (`BigDecimal`, zero `double`/`float`) em `backend/src/main/java/com/cryptostocks/radar/api/` (`MacroIndicatorKey.java`, `RadarTimeframe.java`, `RadarFreshnessStatus.java`, `RadarAssetSnapshotView.java`, `RadarInlineChartView.java`, `RadarMacroSummaryView.java`, `RadarMacroIndicatorView.java`, `CryptoQuoteView.java`, `CryptoAssetSummaryView.java`, `OhlcvCandleView.java`) conforme `contracts/modulith-api.md`
- [ ] T012 [P] Criar portas públicas de leitura (`CryptoMarketDataPort.java`, `RadarSnapshotQueryPort.java` incluindo `findInlineChartData`) e eventos de domínio transacionais (`RadarCycleCompletedEvent.java` com flag `stale`, `RadarMacroUpdatedEvent.java`) em `backend/src/main/java/com/cryptostocks/radar/api/`

### Domínio Puro Java 25 (`com.cryptostocks.radar.domain`) & Motor de Filtros Encadeados Anti-SQLi

- [ ] T013 [P] Criar enums de domínio puros (`RadarViewKey.java`, `TrendLevel.java`, `OscillatorZone.java`, `SupertrendDirection.java`, `RelativePosition.java`, `SignedDirection.java`, `FilterOperator.java`, `MovingAverageType.java`) em `backend/src/main/java/com/cryptostocks/radar/domain/enums/` (ZERO imports Spring/JPA/Jackson/Ta4j)
- [ ] T014 [P] Criar modelos de domínio imutáveis (`RadarAsset.java`, `OhlcvCandle.java`, `MacroIndicator.java`, `AssetTechnicalSnapshot.java`, `ClassicPivotLevels.java`, `FilterAst.java`) em `backend/src/main/java/com/cryptostocks/radar/domain/model/` respeitando todas as invariantes de `BigDecimal` (`MathContext(20, HALF_EVEN)`) e campos canônicos de `data-model.md` (`rd_asset.*`, `rd_ohlcv_candle.*`, `rd_macro_indicator.*`, `rd_asset_snapshot.*`)
- [ ] T015 [P] Implementar a política determinística de precisão decimal adaptativa (`>= $1,00` mínimo 2 casas; `< $1,00` 4..8 casas significativas sem colisão de níveis adjacentes) em `backend/src/main/java/com/cryptostocks/radar/domain/service/AdaptiveDecimalPrecisionPolicy.java` vinculada a `data-model.md` (`rd_asset.price_decimal_places`, `rd_asset_snapshot.price_decimal_places`)
- [ ] T016 [P] Implementar classificadores determinísticos base usados no ciclo e em `Performance`/`Monitor` em `backend/src/main/java/com/cryptostocks/radar/domain/service/SupertrendDirectionResolver.java` (regra estrita `>` → `ALTA`, `<` → `BAIXA`, `compareTo == 0` → `previousDirection` de `rd_indicator_history`) e `backend/src/main/java/com/cryptostocks/radar/domain/service/TrendMatrixClassifier.java` (escore `[-4,+4]` para `1h` [50 barras `1h`], `Curto`, `Médio`, `Longo Prazo` e transições `PREV → CURR` / `STABLE_*`) conforme `data-model.md` (`rd_asset_snapshot.trend_1h`, `rd_asset_snapshot.trend_1h_prev`, `rd_asset_snapshot.trend_1h_transition`, `rd_asset_snapshot.trend_short_term`, `rd_asset_snapshot.trend_medium_term`, `rd_asset_snapshot.trend_long_term`, `rd_asset_snapshot.trend_short_prev`, `rd_asset_snapshot.trend_medium_prev`, `rd_asset_snapshot.trend_long_prev`, `rd_asset_snapshot.trend_short_transition`, `rd_asset_snapshot.trend_medium_transition`, `rd_asset_snapshot.trend_long_transition`, `rd_asset_snapshot.supertrend_1h_dir`, `rd_asset_snapshot.supertrend_4h_dir`, `rd_asset_snapshot.supertrend_1d_dir`, `rd_asset_snapshot.supertrend_1w_dir`, `rd_asset_snapshot.supertrend_1h_flip_price`, `rd_asset_snapshot.supertrend_4h_flip_price`, `rd_asset_snapshot.supertrend_1d_flip_price`, `rd_asset_snapshot.supertrend_1w_flip_price`)
- [ ] T017 Implementar o motor de AST e whitelist estrita anti-SQLi (`sealed interface RadarFilterField`, os 11 enums fechados por visão mapeando coluna/tipo/operadores/sort canônico `<campo>,<asc|desc>` — zero `sortField`/`sortDirection` — além do mapeamento explícito das `11` rotas `/query` para as `12` sub-abas técnicas incluindo `sma`/`ema` em `/moving-averages/query`, `RadarFilterValidator.java` rejeitando campos de outra visão ou SQLi com erro tipado e `ContradictionDetector.java` detectando intervalos mutuamente excludentes sem lançar erro HTTP) em `backend/src/main/java/com/cryptostocks/radar/domain/filter/`

### Portas de Aplicação, Persistência JPA/Criteria (`NULLS LAST`) e Adaptador Ta4j `DecimalNum`

- [ ] T018 [P] Criar portas de entrada (`QueryRadarViewUseCase.java`, `GetMacroHeaderUseCase.java`, `GetInlineChartUseCase.java`, `ManageRadarFavoritesUseCase.java`, `RunRadarCycleUseCase.java`, `RunMacroRefreshUseCase.java`) em `backend/src/main/java/com/cryptostocks/radar/application/port/in/` e portas de saída (`RadarSnapshotRepositoryPort.java`, `OhlcvRepositoryPort.java`, `MacroIndicatorRepositoryPort.java`, `TechnicalSeriesPort.java`, `BinanceMarketPort.java`, `CoinGeckoMarketPort.java`, `MacroDataSourcePort.java`) em `backend/src/main/java/com/cryptostocks/radar/application/port/out/`
- [ ] T019 Criar entidades JPA (`RdAssetEntity.java`, `RdCycleExecutionEntity.java`, `RdOhlcvCandleEntity.java`, `RdMacroIndicatorEntity.java`, `RdMacroIndicatorHistoryEntity.java`, `RdAssetSnapshotEntity.java`, `RdIndicatorHistoryEntity.java`), repositórios Spring Data JPA e mappers em `backend/src/main/java/com/cryptostocks/radar/adapter/out/persistence/` espelhando 1-para-1 todas as restrições e tipos `NUMERIC`/`TIMESTAMPTZ` de `data-model.md` (`rd_asset.*`, `rd_cycle_execution.*`, `rd_ohlcv_candle.*`, `rd_macro_indicator.*`, `rd_macro_indicator_history.*`, `rd_asset_snapshot.*`, `rd_indicator_history.*`) com `ddl-auto=validate` e zero FK inter-módulo
- [ ] T020 Implementar o construtor de consultas parametrizadas JPA Criteria (`RadarSnapshotSpecificationBuilder.java`) e o adaptador `RadarSnapshotPersistenceAdapter.java` em `backend/src/main/java/com/cryptostocks/radar/adapter/out/persistence/` aplicando lógica AND via bind variables (`?`), filtro `favoritesOnly` via coleção de símbolos de `FavoritePort`, busca sanitizada por ticker/nome, preservação padrão de stablecoins (`data-model.md`: `rd_asset_snapshot.is_stablecoin`) e ordenação estrita `NULLS LAST` (`CASE WHEN col IS NULL THEN 1 ELSE 0 END ASC, col ASC/DESC, market_cap_rank ASC`) com paginação canônica `page`/`size`/`sort`
- [ ] T021 [P] Implementar `Ta4jDecimalIndicatorAdapter.java` em `backend/src/main/java/com/cryptostocks/radar/adapter/out/indicator/Ta4jDecimalIndicatorAdapter.java` encapsulando `ta4j-core 0.29.0` exclusivamente com `DecimalNumFactory.getInstance(new MathContext(20, RoundingMode.HALF_EVEN))` (proibido `DoubleNum`) para `RSI(14)`, `SMA`/`EMA`, `MACD(12,26,9)`, `Bollinger(20, 2.0σ)`, `ATR(10)` e bandas base de `Supertrend(10, 3.0)`

### Pipeline de Ingestão Gratuita Top 250, Resiliência, Schedulers e Portas Públicas

- [ ] T022 [P] Implementar `BinancePublicAdapter.java` (`ticker/24hr` 60s + `klines` escalonado + monitoramento do header `X-MBX-USED-WEIGHT-1M` com teto interno `4.500 wt/min`, *cold-start backfill* limitado a `15 req/s`) em `backend/src/main/java/com/cryptostocks/radar/adapter/out/marketdata/BinancePublicAdapter.java` usando `SafeHttpClientPort` (`shared`) e Resilience4j (`CircuitBreaker`, `TimeLimiter`, `Retry` apenas transitórios idempotentes, respeito a `Retry-After`)
- [ ] T023 [P] Implementar `CoinGeckoDemoAdapter.java` (`/coins/markets?per_page=250&page=1` a cada 15 min, `/global` a cada 15 min, fallback `/coins/{id}/ohlc` com teto `2 req/h`, geração de candles sintéticos `SYNTHETIC_STABLE` para stablecoins `USDT`/`PYUSD` sem créditos extras, teto de orçamento `7.200 req/mês` dentro de `7.920/10.000 = 79,2% < 80%`, backoff adaptativo em `75%` da cota mensal e fallback *keyless* de 30 min) em `backend/src/main/java/com/cryptostocks/radar/adapter/out/marketdata/CoinGeckoDemoAdapter.java` usando `SafeHttpClientPort` e Resilience4j
- [ ] T024 [P] Implementar adaptadores de dados macro gratuitos (`AlternativeMeAdapter.java` para Sentimento BTC, `YahooMacroAdapter.java` para `DX-Y.NYB` e `GC=F` com fallback `PAXGUSDT`, e `FredMacroAdapter.java` para `DTWEXBGS`) em `backend/src/main/java/com/cryptostocks/radar/adapter/out/marketdata/` usando `SafeHttpClientPort` e instâncias Resilience4j isoladas por provedor
- [ ] T025 Implementar o orquestrador de ciclo de 5 minutos (`RadarCycleOrchestrationService.java`), os serviços públicos das portas `radar.api` (`CryptoMarketDataPortAdapter.java`, `RadarSnapshotQueryPortAdapter.java`) e os schedulers desacoplados (`SpotQuote60sScheduler.java`, `RadarCycle5mScheduler.java`, `MacroRefresh15mScheduler.java`, `OhlcvStaggeredReconcilerScheduler.java`) em `backend/src/main/java/com/cryptostocks/radar/application/service/` e `backend/src/main/java/com/cryptostocks/radar/adapter/in/scheduler/`, garantindo Virtual Threads (`< 15s` para Top 250), máquina de estados `RUNNING` → `COMPLETED`/`PARTIAL_DEGRADED`/`FAILED` (`data-model.md`: `rd_cycle_execution.status`), *stale-while-revalidate* (`data-model.md`: `rd_asset_snapshot.data_status`), publicação transacional de `RadarCycleCompletedEvent` e `RadarMacroUpdatedEvent` via Outbox e evicção dos caches Caffeine
- [ ] T026 [P] Implementar o listener transacional `FavoriteCacheInvalidationListener.java` (`@ApplicationModuleListener` para `com.cryptostocks.shared.event.FavoriteToggledEvent` filtrando `MarketType.CRYPTO` para invalidar o cache `radar:query` por `ownerId`) em `backend/src/main/java/com/cryptostocks/radar/adapter/in/event/FavoriteCacheInvalidationListener.java`
- [ ] T027 Implementar DTOs REST base imutáveis (`BaseRadarQueryRequest.java`, `BaseFilterConditionDto.java`, `BaseRadarPageEnvelope.java`, `BaseRadarAssetRow.java`, `RadarMetadataResponse.java` com `@Valid`, `DecimalString` via `WRITE_BIGDECIMAL_AS_PLAIN`, `page`/`size`/`sort` canônicos, `nonAdvisoryNotice`) e `RadarMetadataController.java` (`GET /api/v1/radar/metadata`) em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/`

### Fundação Frontend (`frontend/src/features/radar/` e `frontend/src/shared/components/`)

- [ ] T028 [P] Criar tipos TypeScript `strict` derivados de `contracts/openapi.yaml` (zero `any`, `DecimalString` preservado como string) e cliente HTTP + hooks TanStack Query `5.108.4` com cancelamento via `AbortSignal` em `frontend/src/features/radar/api/radarTypes.ts`, `frontend/src/features/radar/api/radarClient.ts` e `frontend/src/features/radar/api/useRadarQueries.ts`
- [ ] T029 [P] Criar contexto de estado isolado por visão (`RadarStateContext.tsx` preservando `favoritesOnly` e cabeçalho macro globalmente, mantendo `conditions[]`/`sort`/`page`/`size`/`maType` por `viewKey` e limpando filtros incompatíveis ao alternar visões) em `frontend/src/features/radar/state/RadarStateContext.tsx`
- [ ] T030 Construir o shell compartilhado `IndicadoresLayout.tsx` + `RadarLayoutPage.tsx`, `RadarViewTabs.tsx` com `tabs-sliding` exibindo as 13 sub-abas unificadas de `Indicadores` lado a lado com `Monitor` `003`, `ChainedFilterBuilder.tsx` com lógica AND, chips em `flex-wrap`, `Aplicar`, `Limpar` e `Counter-TS-TW`, `RadarDataTable.tsx` com TanStack Table `8.21.3`, `skeleton-reveal`, ordenação `icon-swap`, `Rank` e paginação/lotes 50–100, `TechnicalBadges.tsx` com cor + texto acessível e `RadarEmptyState.tsx` em `frontend/src/shared/components/IndicadoresLayout.tsx`, `frontend/src/features/radar/pages/RadarLayoutPage.tsx` e `frontend/src/features/radar/components/` seguindo rigorosamente `DESIGN.md`

**Checkpoint**: Fundação completa (`V020`–`V024`, contratos `radar :: api`, pipeline gratuito Top 250, motor de filtros AND anti-SQLi, shell frontend `IndicadoresLayout` e 13 sub-abas unificadas) — implementação das User Stories pode prosseguir em paralelo ou por prioridade.

---

## Phase 3: User Story 1 — Contexto Macro, Triagem de Força Relativa (`BTC x ALT`), `Performance`, Filtro Encadeado e Gráfico Inline (Priority: P1) 🎯 MVP

**Goal**: Entregar o MVP funcional do Radar com cabeçalho macro persistente de 4 indicadores (cadência 15m e degradação graciosa isolada), visões `BTC x ALT` e `Performance` (com `Tendência de Curto Prazo`), motor de filtros encadeados AND com detecção de contradição, paginação + recorte de `Rank` e modal de gráfico rápido compartilhado (`QuickChartModal`) em 1 clique preservando contexto integral.

**Independent Test**: Abrir `/radar`, validar os 4 cards macro (incluindo degradação isolada de 1 indicador), aplicar filtros encadeados AND (`btcRel1d >= 10` E `btcRel30d > 20`; filtro contraditório; `perf1d > 0` E `trendShortTerm IN [ALTA, ALTA_FORTE]`; `rank <= 100`), paginar resultados e abrir, alternar os 5 timeframes (`30m`/`1h`/`4h`/`1d`/`1w`) e fechar (`ESC`) o `QuickChartModal` retornando exatamente à mesma página, ordenação e filtros.

### Testes da User Story 1 (`Gate G7`) ⚠️

> **NOTE**: Escrever os testes unitários, de contrato e de resiliência ANTES da implementação final para validar o comportamento determinístico.

- [ ] T031 [P] [US1] Criar testes unitários puros `BigDecimal` para força relativa contra BTC (`BTC x ALT` incl. próprio BTC = `0.0000%` e `1 + r_btc <= 0 -> NULL`), retornos `Performance` (6 janelas + histórico insuficiente) e motor de filtros AND/contradições/whitelist anti-SQLi em `backend/src/test/java/com/cryptostocks/radar/domain/BtcAltPerformanceAndFilterTest.java`
- [ ] T032 [P] [US1] Criar testes `MockMvc` de contrato OpenAPI 3.1, cabeçalhos OWASP, RFC 9457, rejeição anti-SQLi (`422`), campo de outra visão (`422`), Bucket4j (`429` + `Retry-After`), filtro contraditório (`200 OK` + `contradictoryFiltersDetected: true`) e gráfico inline em `backend/src/test/java/com/cryptostocks/radar/adapter/in/web/RadarMacroScreeningAndChartControllerTest.java`
- [ ] T033 [P] [US1] Criar testes de integração WireMock validando degradação parcial isolada no cabeçalho macro (`GOLD_TREND` em `STALE`/`UNAVAILABLE` enquanto demais 3 permanecem `FRESH`), fallback `PAXGUSDT`/FRED e respeito a HTTP `429` + `Retry-After` em `backend/src/test/java/com/cryptostocks/radar/adapter/out/marketdata/MacroAndMarketDegradationWireMockTest.java`
- [ ] T034 [P] [US1] Criar testes Vitest + Testing Library cobrindo `MacroHeaderBar` (4 cards + degradação isolada), `ChainedFilterBuilder` (empilhamento AND, estado vazio contraditório, `Limpar`), `BtcAltView`, `PerformanceView`, modo `Tela cheia` e preservação de página/filtros ao abrir/alternar timeframes/fechar (`ESC`) o `QuickChartModal` em `frontend/src/features/radar/__tests__/Us1MacroScreeningAndChart.test.tsx`

### Implementação da User Story 1

- [ ] T035 [P] [US1] Implementar `BtcRelativeStrengthCalculator.java` (fórmula composta `((1+r_alt)/(1+r_btc)-1)*100` em `1h`/`1d`/`7d`/`30d`/`120d`, retorno `Performance` em `1d`/`1w`/`1m`/`3m`/`6m`/`1y` e variações `1h`/`4h`) em `backend/src/main/java/com/cryptostocks/radar/domain/service/BtcRelativeStrengthCalculator.java` alimentando `data-model.md` (`rd_asset_snapshot.btc_rel_1h`, `rd_asset_snapshot.btc_rel_1d`, `rd_asset_snapshot.btc_rel_7d`, `rd_asset_snapshot.btc_rel_30d`, `rd_asset_snapshot.btc_rel_120d`, `rd_asset_snapshot.price_change_1h_pct`, `rd_asset_snapshot.price_change_4h_pct`, `rd_asset_snapshot.perf_1d`, `rd_asset_snapshot.perf_1w`, `rd_asset_snapshot.perf_1m`, `rd_asset_snapshot.perf_3m`, `rd_asset_snapshot.perf_6m`, `rd_asset_snapshot.perf_1y`)
- [ ] T036 [US1] Implementar `MacroHeaderService.java` (atualização 15m com isolamento por indicador, classificação Fear & Greed e tendência 5 níveis para Dólar/Ouro, preservação de leitura anterior em `STALE` ou `UNAVAILABLE` inicial) em `backend/src/main/java/com/cryptostocks/radar/application/service/MacroHeaderService.java` respeitando `data-model.md` (`rd_macro_indicator.*`, `rd_macro_indicator_history.*`) e `RadarMacroController.java` (`GET /api/v1/radar/macro`) em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarMacroController.java`
- [ ] T037 [US1] Implementar `RadarScreeningService.java` (`@Transactional(readOnly = true)`, validação AST, conversão FX via `CurrencyPreferencePort` + `FxRatePort` mantendo `USD` padrão, detecção de filtros contraditórios, projeção `BtcAltRow` e `PerformanceRow` com `trendShortTerm`) em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarScreeningService.java` e endpoints `POST /api/v1/radar/btc-alt/query` e `POST /api/v1/radar/performance/query` em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarScreeningController.java`
- [ ] T038 [US1] Implementar `InlineChartService.java` (`30m` sob demanda com cache Caffeine 5 min + `1h`/`4h`/`1d`/`1w` via `rd_ohlcv_candle`, cálculo de `RSI-14` e `Média RSI-14`, conversão na moeda preferida e `priceDecimalPlaces`, servindo também `RadarSnapshotQueryPort.findInlineChartData` para `003 monitor`) em `backend/src/main/java/com/cryptostocks/radar/application/service/InlineChartService.java` e `RadarInlineChartController.java` (`GET /api/v1/radar/assets/{symbol}/inline-chart`) em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarInlineChartController.java`
- [ ] T039 [P] [US1] Implementar `MacroHeaderBar.tsx` (4 cartões persistentes com `SpotlightCard-TS-TW`, `StaleDataBadge`/`StatusMark-TS-TW` isolados por indicador, `NonAdvisoryNotice` e `skeleton-reveal`) em `frontend/src/features/radar/components/MacroHeaderBar.tsx` e o seletor rápido `Selecione uma crypto` (`menu-dropdown` via Portal) + alternância `Tela cheia` integrados à barra superior de `IndicadoresLayout.tsx` e `RadarLayoutPage.tsx`
- [ ] T040 [P] [US1] Implementar as visões `BtcAltView.tsx` (5 janelas relativas ao BTC, ordenação por coluna, `Rank`, filtro encadeado AND) em `frontend/src/features/radar/pages/views/BtcAltView.tsx` e `PerformanceView.tsx` (6 janelas + crachá `Tendência de Curto Prazo` antiaramadilha) em `frontend/src/features/radar/pages/views/PerformanceView.tsx`
- [ ] T041 [US1] Implementar o modal compartilhado `QuickChartModal.tsx` em `frontend/src/shared/components/QuickChartModal.tsx` (`React Portal` + receita `modal` + fechamento `ESC`, `TradingViewChart` Lightweight Charts `5.3.0` API v5 `addSeries` com Pane 0 Preço, Pane 1 Volume 40% opacidade, Pane 2 RSI-14/Média RSI linhas `30`/`70`, seletor de 5 timeframes `30m`/`1h`/`4h`/`Diário`/`Semanal` com cancelamento `AbortSignal`, preservação da instância da tabela abaixo e `NonAdvisoryNotice`), conectado a `IndicadoresLayout` (`002` + `003`)

**Checkpoint**: User Story 1 (MVP) 100% funcional e testável de forma independente — entrega leitura macro, `BTC x ALT`, `Performance`, filtros encadeados AND e `QuickChartModal` compartilhado sem perda de contexto.

---

## Phase 4: User Story 2 — Triagem Multi-Horizonte de Tendências e Osciladores de Momento (`Tendências`, `RSI` e `Estocástico`) (Priority: P1)

**Goal**: Entregar a matriz de 3 horizontes + 3 direções de transição (`Tendências`), as 8 colunas numéricas de `RSI` com crachás exatos nas fronteiras `30`/`70` e filtros de faixa neutra/Rank, e o `Estocástico` Rápido e Lento com valores e status independentes.

**Independent Test**: Navegar pelas abas `Tendência`, `RSI` e `Stoch`; validar divergências entre Curto/Médio/Longo Prazo e transições (`Alta → Alta Forte`), verificar fronteiras exatas de RSI (`29.9999` vermelho, `30.0000` e `70.0000` cinza, `70.0001` verde), aplicar filtro de faixa neutra (`rsi4h >= 45`, `rsi4h <= 55`, `rsi1d >= 45`, `rsi1d <= 55`, `rank <= 100`) e validar status independentes de Estocástico Rápido vs. Lento.

### Testes da User Story 2 (`Gate G7`) ⚠️

- [ ] T042 [P] [US2] Criar testes unitários puros `BigDecimal` validando `TrendMatrixClassifier` (escore `[-4,+4]`, divergências entre horizontes, `trend_1h` [50 barras `1h`] para `003` e composição de transições `PREV → CURR` / `STABLE_*`), `RsiZoneClassifier` (limiares exatos `29.9999`, `30.0000`, `70.0000`, `70.0001`) e `StochasticCalculator` (Rápido `%K(14,1)` vs Lento `%K(14,3)`, divergência de status e caso `H14 == L14 -> 50.0000`) em `backend/src/test/java/com/cryptostocks/radar/domain/TrendsRsiAndStochasticDomainTest.java`
- [ ] T043 [P] [US2] Criar testes `MockMvc` para `POST /api/v1/radar/trends/query`, `POST /api/v1/radar/rsi/query` (incluindo faixa neutra `45–55` + `rank <= 100` e paginação) e `POST /api/v1/radar/stochastic/query` em `backend/src/test/java/com/cryptostocks/radar/adapter/in/web/RadarTrendsAndOscillatorsControllerTest.java`
- [ ] T044 [P] [US2] Criar testes Vitest + Testing Library validando crachás de cor + texto de `Tendências`, fronteiras `30`/`70` + 8 colunas de `RSI` e independência de status em `Stoch` em `frontend/src/features/radar/__tests__/Us2TrendsRsiAndStochViews.test.tsx`

### Implementação da User Story 2

- [ ] T045 [P] [US2] Implementar `RsiZoneClassifier.java` (`< 30 -> SOBREVENDIDO`, `30 <= x <= 70 -> NEUTRO`, `> 70 -> SOBRECOMPRADO`) e `StochasticCalculator.java` (`%K(14,1)` Rápido e `%K(14,3)` Lento com status independentes `< 20` / `20–80` / `> 80`) em `backend/src/main/java/com/cryptostocks/radar/domain/service/RsiZoneClassifier.java` e `backend/src/main/java/com/cryptostocks/radar/domain/service/StochasticCalculator.java` (`data-model.md`: `rd_asset_snapshot.rsi_1h`, `rd_asset_snapshot.rsi_ma_1h`, `rd_asset_snapshot.rsi_4h`, `rd_asset_snapshot.rsi_ma_4h`, `rd_asset_snapshot.rsi_1d`, `rd_asset_snapshot.rsi_ma_1d`, `rd_asset_snapshot.rsi_1w`, `rd_asset_snapshot.rsi_ma_1w`, `rd_asset_snapshot.rsi_1h_zone`, `rd_asset_snapshot.rsi_4h_zone`, `rd_asset_snapshot.rsi_1d_zone`, `rd_asset_snapshot.rsi_1w_zone`, `rd_asset_snapshot.stoch_fast_value`, `rd_asset_snapshot.stoch_slow_value`, `rd_asset_snapshot.stoch_fast_status`, `rd_asset_snapshot.stoch_slow_status`)
- [ ] T046 [US2] Integrar o cálculo de Tendências (`TrendMatrixClassifier` de `T016`), RSI e Estocástico ao ciclo de 5 minutos em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarCycleOrchestrationService.java`, adicionar mapeamentos em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarScreeningService.java` e expor `POST /api/v1/radar/trends/query`, `POST /api/v1/radar/rsi/query` e `POST /api/v1/radar/stochastic/query` em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarScreeningController.java`
- [ ] T047 [P] [US2] Implementar `TrendsView.tsx` (3 colunas de estado + 3 de transição PT-BR preservando divergências) em `frontend/src/features/radar/pages/views/TrendsView.tsx`, `RsiView.tsx` (8 colunas numéricas + crachás vermelho/cinza/verde com texto acessível + atalhos de faixa neutra/Rank) em `frontend/src/features/radar/pages/views/RsiView.tsx` e `StochasticView.tsx` (colunas independentes Rápido e Lento) em `frontend/src/features/radar/pages/views/StochasticView.tsx`

**Checkpoint**: User Stories 1 e 2 independentemente testáveis e integradas no shell `Indicadores`.

---

## Phase 5: User Story 3 — Monitoramento de Virada de Tendência, Anomalias de Volume, `MACD` e Bandas de `Bollinger` (Priority: P2)

**Goal**: Entregar `Supertrend` (4 tempos gráficos com preço exato de virada e regra determinística de empate), `Volume de Atenção` (`>= 2×` média de 10 barras diárias com direção e sem recomendação), `MACD Signal` preservando stablecoins como sinal heurístico *risk-off*, e `Bollinger` com duas colunas explícitas de cruzamento e sobreposição automática de Bandas de Bollinger no gráfico rápido.

**Independent Test**: Validar nas abas `Supertrend`, `Volume de Atenção`, `MACD Signal` e `Bollinger`: desempate exato `Preço Atual == Preço de Virada`, filtro `Diário = ALTA` E `4h = ALTA` ordenado por `rank,asc`, listagem apenas `>= 2×` em Volume de Atenção, presença de stablecoins (`USDT`, `USDC`, `PYUSD`) no MACD e ativação automática do overlay `BOLLINGER` ao abrir o `QuickChartModal` pela tela `Bollinger`.

### Testes da User Story 3 (`Gate G7`) ⚠️

- [ ] T048 [P] [US3] Criar testes unitários puros `BigDecimal` para `SupertrendDirectionResolver` (`>`, `<` e empate exato mantendo `previousDirection`), `AttentionVolumeCalculator` (`ratio >= 2.0000` vs `< 2.0000`, `avg10d == 0`, histórico `< 12` barras diárias [`close_{t-11}..close_t` → `11` variações], `POSITIVO`/`NEGATIVO`), `MacdStatusClassifier` (incluindo stablecoin `isStablecoin = true` positiva) e `BollingerPositionClassifier` (`ABAIXO` superior + `ACIMA` inferior = dentro das bandas) em `backend/src/test/java/com/cryptostocks/radar/domain/SupertrendAttentionMacdBollingerDomainTest.java`
- [ ] T049 [P] [US3] Criar testes `MockMvc` para `POST /api/v1/radar/supertrend/query`, `POST /api/v1/radar/attention-volume/query` (`onlyTriggered=true`), `POST /api/v1/radar/macd/query` (comprovando presença de `USDT`/`USDC`/`PYUSD` com `isStablecoin: true`), `POST /api/v1/radar/bollinger/query` e `GET /api/v1/radar/assets/{symbol}/inline-chart?overlays=BOLLINGER` em `backend/src/test/java/com/cryptostocks/radar/adapter/in/web/RadarVolatilityAndMomentumControllerTest.java`
- [ ] T050 [P] [US3] Criar testes Vitest + Testing Library cobrindo `SupertrendView`, `AttentionVolumeView`, `MacdView` (exibição explícita de stablecoins) e `BollingerView` (disparo automático de `overlays=BOLLINGER` no `QuickChartModal`) em `frontend/src/features/radar/__tests__/Us3SupertrendAttentionMacdBollinger.test.tsx`

### Implementação da User Story 3

- [ ] T051 [P] [US3] Implementar `AttentionVolumeCalculator.java` (`|dailySignedChangePct| / avg10d >= 2.0000` com mínimo de `12` barras diárias, `POSITIVO`/`NEGATIVO`), `MacdStatusClassifier.java` (status `POSITIVO`/`NEGATIVO` preservando stablecoins via `is_stablecoin = true`) e `BollingerPositionClassifier.java` (`bbUpperPosition` e `bbLowerPosition` em `ACIMA`/`ABAIXO`) em `backend/src/main/java/com/cryptostocks/radar/domain/service/` (`data-model.md`: `rd_asset_snapshot.daily_signed_change_pct`, `rd_asset_snapshot.daily_abs_change_pct`, `rd_asset_snapshot.avg_10d_abs_change_pct`, `rd_asset_snapshot.attention_volume_ratio`, `rd_asset_snapshot.attention_volume_triggered`, `rd_asset_snapshot.attention_volume_direction`, `rd_asset_snapshot.macd_line`, `rd_asset_snapshot.macd_signal_line`, `rd_asset_snapshot.macd_histogram`, `rd_asset_snapshot.macd_status`, `rd_asset_snapshot.bb_upper_price`, `rd_asset_snapshot.bb_middle_price`, `rd_asset_snapshot.bb_lower_price`, `rd_asset_snapshot.bb_upper_position`, `rd_asset_snapshot.bb_lower_position`)
- [ ] T052 [US3] Integrar `Supertrend` (`SupertrendDirectionResolver` de `T016`), `Volume de Atenção`, `MACD` e `Bollinger` ao ciclo de 5 min em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarCycleOrchestrationService.java`, estender `InlineChartService.java` para retornar `bollingerOverlay[]` quando `overlays` contiver `BOLLINGER`, atualizar `RadarScreeningService.java` (incluindo conversão FX de `supertrend*FlipPrice` e `bb*Price` e default `onlyTriggered=true`) e expor os 4 endpoints `/supertrend/query`, `/attention-volume/query`, `/macd/query`, `/bollinger/query` em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarScreeningController.java`
- [ ] T053 [P] [US3] Implementar `SupertrendView.tsx` (direção + preço exato de virada com precisão decimal adaptativa em 4 timeframes), `AttentionVolumeView.tsx` (destaque `--sem-warn` para `>= 2×`, direção `+`/`−`, zero linguagem de compra/venda, estrela de Favoritos + gráfico rápido), `MacdView.tsx` (preservando stablecoins com selo heurístico *risk-off*) e `BollingerView.tsx` (2 colunas de posição + abertura do `QuickChartModal` com `defaultOverlays={['BOLLINGER']}`) em `frontend/src/features/radar/pages/views/`
- [ ] T054 [US3] Adicionar renderização das 3 `LineSeries` de Bandas de Bollinger no Pane 0 em `frontend/src/shared/components/QuickChartModal.tsx` conectada ao parâmetro `overlays=BOLLINGER` de `BollingerView.tsx`

**Checkpoint**: User Stories 1, 2 e 3 independentemente testáveis, cobrindo 9 das 12 sub-abas técnicas do Radar.

---

## Phase 6: User Story 4 — Matriz de Médias Móveis (`SMA / EMA`) e Níveis de `Suportes e Resistências` (Priority: P2)

**Goal**: Entregar a matriz de alinhamento `SMA` / `EMA` (`9` vs `12`/`26`/`50`/`100`) e cruzamento `EMA 12 x EMA 50` em `1h`/`4h`/`Diário`, os 6 níveis determinísticos de `Suportes e Resistências` via **Pivot Points Clássicos (base diária)** (`S1–S3`, `R1–R3`) com precisão decimal adaptativa e cópia em 1 clique, e tratamento explícito (`—` + `NULLS LAST`) para ativos de histórico curto.

**Independent Test**: Acessar as sub-abas `SMA`, `EMA` e `Suportes e Resistências`, alternar entre `SMA` e `EMA`, filtrar `ema12Vs50_4h = ACIMA` E `ema12Vs50_1d = ACIMA`, validar a invariante `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3`, confirmar formatação decimal adaptativa (`BTC >= $1,00` vs micro-token `$0,00001234`), copiar níveis em 1 clique e validar `—` ao final da ordenação em ativo recém-listado.

### Testes da User Story 4 (`Gate G7`) ⚠️

- [ ] T055 [P] [US4] Criar testes unitários puros `BigDecimal` para `MovingAverageAlignmentCalculator` (`SMA`/`EMA` `9` vs `12`/`26`/`50`/`100` + `EMA 12x50` `1h`/`4h`/`1d` + colunas `NULL` por histórico curto), `ClassicPivotPointsCalculator` (invariante `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3` em ativos caros e microcaps `< $0.0001`) e `AdaptiveDecimalPrecisionPolicy` (`2..8` casas sem colisão) em `backend/src/test/java/com/cryptostocks/radar/domain/MovingAveragesAndPivotsDomainTest.java`
- [ ] T056 [P] [US4] Criar testes `MockMvc` para `POST /api/v1/radar/moving-averages/query` (`maType: SMA` e `EMA`, filtro `ema12Vs50_4h`/`ema12Vs50_1d`) e `POST /api/v1/radar/support-resistance/query` (`method: CLASSIC_DAILY_PIVOT_POINTS`, precisão adaptativa e ativo de histórico curto ordenado ao final) em `backend/src/test/java/com/cryptostocks/radar/adapter/in/web/RadarMovingAveragesAndPivotsControllerTest.java`
- [ ] T057 [P] [US4] Criar testes Vitest + Testing Library cobrindo `MovingAveragesView` (alternância `SMA`/`EMA` + abas `SMA`/`EMA`), `SupportResistanceView` e `PivotLevelCopyCell` (formatação decimal adaptativa, marcador `—` e ação de cópia em 1 clique) em `frontend/src/features/radar/__tests__/Us4MovingAveragesAndPivots.test.tsx`

### Implementação da User Story 4

- [ ] T058 [P] [US4] Implementar `MovingAverageAlignmentCalculator.java` (`SMA`/`EMA` `9` vs `12`/`26`/`50`/`100` e `EMA 12 x EMA 50` em `1h`/`4h`/`1d`, retornando `null` isoladamente quando histórico `< N`) e `ClassicPivotPointsCalculator.java` (`PP`, `S1–S3`, `R1–R3` a partir da barra diária UTC fechada anterior garantindo `S3 <= S2 <= S1 <= PP <= R1 <= R2 <= R3`) em `backend/src/main/java/com/cryptostocks/radar/domain/service/` (`data-model.md`: `rd_asset_snapshot.sma_9_vs_12`, `rd_asset_snapshot.sma_9_vs_26`, `rd_asset_snapshot.sma_9_vs_50`, `rd_asset_snapshot.sma_9_vs_100`, `rd_asset_snapshot.ema_9_vs_12`, `rd_asset_snapshot.ema_9_vs_26`, `rd_asset_snapshot.ema_9_vs_50`, `rd_asset_snapshot.ema_9_vs_100`, `rd_asset_snapshot.ema_12_vs_50_1h`, `rd_asset_snapshot.ema_12_vs_50_4h`, `rd_asset_snapshot.ema_12_vs_50_1d`, `rd_asset_snapshot.pivot_point`, `rd_asset_snapshot.support_1`, `rd_asset_snapshot.support_2`, `rd_asset_snapshot.support_3`, `rd_asset_snapshot.resistance_1`, `rd_asset_snapshot.resistance_2`, `rd_asset_snapshot.resistance_3`)
- [ ] T059 [US4] Integrar `MovingAverageAlignmentCalculator` e `ClassicPivotPointsCalculator` ao ciclo de 5 min em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarCycleOrchestrationService.java`, adicionar suporte a `maType` (`SMA`/`EMA`) e conversão FX dos 6 níveis de Pivot Points em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarScreeningService.java` e expor `POST /api/v1/radar/moving-averages/query` e `POST /api/v1/radar/support-resistance/query` em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarScreeningController.java`
- [ ] T060 [P] [US4] Implementar `MovingAveragesView.tsx` (atendendo ambas as sub-abas `SMA` e `EMA` da barra `tabs-sliding` mais seletor inline `SMA`/`EMA`, colunas `9 vs 12/26/50/100` e `EMA 12 x EMA 50` em `1h`/`4h`/`Diário`, com postura estritamente heurística sem apresentar *Golden Cross* como garantia) em `frontend/src/features/radar/pages/views/MovingAveragesView.tsx`
- [ ] T061 [P] [US4] Implementar `PivotLevelCopyCell.tsx` (formatação pura a partir de `DecimalString` com `priceDecimalPlaces`, alinhamento `text-right font-mono tabular-nums`, fallback `—` para nulos, botão copiar em 1 clique com ícone `lucide-react` `Copy`/`Check`, `tooltip` e feedback `toast`) em `frontend/src/features/radar/components/PivotLevelCopyCell.tsx` e `SupportResistanceView.tsx` (preço atual, `Rank`, `S1–S3` decrescentes e `R1–R3` crescentes) em `frontend/src/features/radar/pages/views/SupportResistanceView.tsx`

**Checkpoint**: Todas as 11 rotas técnicas REST e todas as 12 sub-abas técnicas do Radar (além da sub-aba `Monitor` `003` na barra unificada de 13 abas) estão funcionais e testadas.

---

## Phase 7: User Story 5 — Continuidade de Favoritos Entre Telas e Fluxo Integrado Multi-Estratégia (Priority: P3)

**Goal**: Unificar instantaneamente Favoritos Cripto entre todas as visões do Radar e o Portfólio (`001`) via `FavoritePort` (`shared` `sh_user_favorites` com `owner_id` + RLS), garantir limpeza automática de filtros incompatíveis na troca de telas preservando cabeçalho macro e `Favoritos`, estado vazio orientativo e postura não-consultiva contínua.

**Independent Test**: Marcar 3 ativos com estrela em `Performance` ou `Volume de Atenção`, ativar o filtro global `Favoritos` e atravessar todas as 12 sub-abas do Radar confirmando os mesmos 3 ativos (e reflexo imediato em `FavoritePort` / Portfólio); testar transição `RSI` (`rsi4h >= 62` + `Favoritos`) → `Bollinger` sem erro; remover todos os favoritos e validar o estado vazio orientativo `NO_FAVORITES_SELECTED` com desativação em 1 clique.

### Testes da User Story 5 (`Gate G7`) ⚠️

- [ ] T062 [P] [US5] Criar teste de integração `MockMvc` + Testcontainers validando `GET/PUT/DELETE /api/v1/radar/favorites*` delegados a `FavoritePort` (`shared` sob `owner_id` + RLS), sincronismo instantâneo com `FavoriteToggledEvent` invalidando `radar:query`, filtro `favoritesOnly: true` em múltiplas visões e resposta `200 OK` com `emptyReason: "NO_FAVORITES_SELECTED"` quando vazio em `backend/src/test/java/com/cryptostocks/radar/adapter/in/web/RadarFavoritesSyncIntegrationTest.java`
- [ ] T063 [P] [US5] Criar testes Vitest + Testing Library validando clique na estrela (`ClickSpark-TS-TW` + `icon-swap`), persistência global do toggle `Favoritos` entre todas as 12 abas, limpeza segura de filtros incompatíveis na transição `RSI` → `Bollinger`, estado vazio orientativo de Favoritos e presença de `NonAdvisoryNotice` em todo o fluxo em `frontend/src/features/radar/__tests__/Us5FavoritesAndFlowContinuity.test.tsx`

### Implementação da User Story 5

- [ ] T064 [US5] Implementar `RadarFavoritesService.java` (validando existência do símbolo no universo monitorado, resolvendo `OwnerId` via `OwnerContextPort` e delegando 100% a `FavoritePort` com `MarketType.CRYPTO` sem criar tabela duplicada) em `backend/src/main/java/com/cryptostocks/radar/application/service/RadarFavoritesService.java` e `RadarFavoritesController.java` (`GET /api/v1/radar/favorites`, `PUT /api/v1/radar/favorites/{symbol}`, `DELETE /api/v1/radar/favorites/{symbol}`) em `backend/src/main/java/com/cryptostocks/radar/adapter/in/web/RadarFavoritesController.java`
- [ ] T065 [US5] Integrar ação de estrela em 1 clique com otimismo + invalidação TanStack Query (`ClickSpark-TS-TW` + `icon-swap` `Star` em `--sem-warn`, nunca emoji) em `frontend/src/features/radar/components/RadarDataTable.tsx`, o controle global `Favoritos` na barra superior de `frontend/src/features/radar/pages/RadarLayoutPage.tsx`, o estado vazio orientativo `NO_FAVORITES_SELECTED` com botão de desativação em 1 clique em `frontend/src/features/radar/components/RadarEmptyState.tsx` e a limpeza segura de filtros incompatíveis ao trocar de sub-aba em `frontend/src/features/radar/state/RadarStateContext.tsx`

**Checkpoint**: Fluxo integrado ponta a ponta (`US1`–`US5`) concluído com continuidade de favoritos (`001` ↔ `002`), limpeza segura de filtros e postura 100% não-consultiva.

---

## Phase 8: Polish & Cross-Cutting Concerns (Integração Real, Arquitetura, Polimento `DESIGN.md` e Gates `G1`–`G8`)

**Purpose**: Verificação integrada com PostgreSQL 18 + TimescaleDB real, verificação arquitetural Spring Modulith + ArchUnit, auditoria visual `DESIGN.md`/`impeccable` e execução integral dos gates de qualidade e segurança (`quickstart.md`).

- [ ] T066 [P] Implementar testes de integração reais com Testcontainers (`timescale/timescaledb:2.31.2-pg18`) validando Flyway `V020`–`V024`, hipertabelas `rd_ohlcv_candle`/`rd_macro_indicator_history`/`rd_indicator_history`, constraints `NUMERIC`/`CHECK`/Pivot Points, ordenação `NULLS LAST` em ASC/DESC e preservação de stablecoins em `backend/src/test/java/com/cryptostocks/radar/adapter/out/persistence/RadarPersistenceIntegrationTest.java`
- [ ] T067 [P] Implementar `ModulithEventIntegrationTest.java` em `backend/src/test/java/com/cryptostocks/radar/ModulithEventIntegrationTest.java` validando gravação transacional de `RadarCycleCompletedEvent` e `RadarMacroUpdatedEvent` em `event_publication` (Transactional Outbox) e entrega de dados via `RadarSnapshotQueryPort`/`CryptoMarketDataPort` com zero chamadas HTTP externas duplicadas
- [ ] T068 [P] Implementar verificação arquitetural Spring Modulith + ArchUnit (`ApplicationModules.verify()`, zero ciclos no DAG, `radar.domain` 100% JDK puro sem Spring/JPA/Jackson/Ta4j, zero `double`/`float`/`Double`/`Float` em `domain`/`api`, zero `DoubleNum`, zero `@Entity` em `web`/`api`, zero `@Autowired` em campos) em `backend/src/test/java/com/cryptostocks/radar/RadarArchitectureTest.java`
- [ ] T069 Realizar passagem de auditoria e polimento visual (`DESIGN.md` + skill `impeccable`) nos componentes de `frontend/src/features/radar/`: verificar 7 estados interativos completos, contraste WCAG 2.1 AA em Dark (`Obsidian Precision`) e Light (`Porcelain & Emerald`), responsividade Desktop/Mobile (`overflow-x-auto` com 1ª coluna fixa, alvos `>= 44×44px`), `prefers-reduced-motion`, zero texto `< 13px`, zero violeta `OKLCH 270°–330°`, zero `dangerouslySetInnerHTML`, zero GSAP/Hugeicons e zero emojis como ícone
- [ ] T070 Executar validação completa de `specs/002-radar-cripto/quickstart.md` (cenários V1–V6, suíte Maven `mvnw test` + `mvnw verify -Psecurity-audit` com OWASP Dependency-Check/CycloneDX SBOM, `npx tsc --noEmit`, `vitest run` sobre `frontend/src/features/radar/`, `npm audit --audit-level=high` e testes anti-SQLi/Bucket4j) e registrar evidências de conformidade em `specs/002-radar-cripto/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Upstream Prerequisite (`007` / `shared`)**: Deve existir previamente (`OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `SafeHttpClientPort`, `AssetDirectoryPort`, `TextSanitizerPort`, `Clock`, `ProblemDetail`, `sh_user_favorites`).
- **Phase 1 (Setup)**: Depende do pré-requisito `shared` — pode iniciar imediatamente após a fundação `shared`.
- **Phase 2 (Foundational)**: Depende da conclusão da Phase 1 — **BLOQUEIA** todas as User Stories (`Phase 3`–`Phase 7`).
  - Ordem interna recomendada: `V020` → `V021` → `V022` → `V023` → `V024` (sequenciais por FK interna `rd_asset`/`rd_cycle_execution`) em paralelo com `T011`–`T018` e `T028`–`T029`; em seguida `T019`–`T027` e `T030`.
- **User Stories (`Phase 3`–`Phase 7`)**: Todas dependem da conclusão da Phase 2.
  - **Phase 3 — US1 (P1 🎯 MVP)**: Independente das demais stories (`TrendMatrixClassifier` e `SupertrendDirectionResolver` já residem na Phase 2).
  - **Phase 4 — US2 (P1)**: Independente de US1 no backend; no frontend conecta-se ao `IndicadoresLayout`/`QuickChartModal` (concluídos na Phase 2/US1).
  - **Phase 5 — US3 (P2)**: Independente; estende `QuickChartModal.tsx` (US1) com overlay automático `BOLLINGER`.
  - **Phase 6 — US4 (P2)**: Independente; conecta `SMA`/`EMA` e `Suportes e Resistências` às abas `tabs-sliding` da Phase 2.
  - **Phase 7 — US5 (P3)**: Conecta a estrela de `Favoritos` e a continuidade de navegação sobre todas as visões (`US1`–`US4`).
- **Phase 8 (Polish)**: Depende da conclusão de todas as User Stories desejadas (`US1`–`US5`).

### Within Each User Story

1. Testes (`Gate G7`) escritos primeiro e falhando antes da implementação.
2. Serviços puros de domínio (`BigDecimal`) antes de serviços de aplicação.
3. Serviços de aplicação e integração ao ciclo de 5m antes dos controllers REST.
4. Endpoints backend sincronizados com `contracts/openapi.yaml` antes da validação ponta a ponta das views frontend.

### Parallel Opportunities

- **Setup**: `T002`, `T003`, `T004`, `T005` podem rodar simultaneamente após `T001`.
- **Foundational**: Contratos `radar.api` (`T011`, `T012`), enums/modelos/classificadores/política de domínio (`T013`–`T016`), portas de aplicação (`T018`), `Ta4jDecimalIndicatorAdapter` (`T021`), adaptadores de fontes gratuitas (`T022`, `T023`, `T024`), listener de cache (`T026`) e cliente/estado frontend (`T028`, `T029`) podem rodar em paralelo.
- **User Stories**: Após a Phase 2, equipes paralelas podem executar `US1`, `US2`, `US3` e `US4` simultaneamente em arquivos distintos (respeitando integração coordenada em `RadarCycleOrchestrationService.java`, `RadarScreeningService.java`, `RadarScreeningController.java` e `QuickChartModal.tsx`).

---

## Parallel Examples

### Parallel Example — Phase 2 (Foundational)

```bash
# Executar em paralelo após T001..T005:
Task: "T011 [P] Criar enums e records públicos imutáveis em backend/src/main/java/com/cryptostocks/radar/api/"
Task: "T013 [P] Criar enums de domínio puros em backend/src/main/java/com/cryptostocks/radar/domain/enums/"
Task: "T016 [P] Implementar SupertrendDirectionResolver e TrendMatrixClassifier"
Task: "T021 [P] Implementar Ta4jDecimalIndicatorAdapter.java (DecimalNumFactory)"
Task: "T022 [P] Implementar BinancePublicAdapter.java"
Task: "T023 [P] Implementar CoinGeckoDemoAdapter.java (7.200 req/mês dentro de 79,2% < 80%)"
Task: "T024 [P] Implementar adaptadores macro Alternative.me/Yahoo/PAXGUSDT/FRED"
Task: "T028 [P] Criar cliente HTTP tipado e hooks TanStack Query em frontend/src/features/radar/api/"
```

### Parallel Example — User Story 1 (MVP)

```bash
# 1. Lançar todos os testes de US1 em paralelo:
Task: "T031 [P] [US1] BtcAltPerformanceAndFilterTest.java"
Task: "T032 [P] [US1] RadarMacroScreeningAndChartControllerTest.java"
Task: "T033 [P] [US1] MacroAndMarketDegradationWireMockTest.java"
Task: "T034 [P] [US1] Us1MacroScreeningAndChart.test.tsx"

# 2. Lançar domínio + UI paralelos de US1:
Task: "T035 [P] [US1] BtcRelativeStrengthCalculator.java"
Task: "T039 [P] [US1] MacroHeaderBar.tsx + seletor Selecione uma crypto + Tela cheia"
Task: "T040 [P] [US1] BtcAltView.tsx e PerformanceView.tsx"
```

### Parallel Example — User Story 3

```bash
# Lançar cálculos de domínio independentes de US3 em paralelo:
Task: "T051 [P] [US3] AttentionVolumeCalculator.java, MacdStatusClassifier.java e BollingerPositionClassifier.java"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Confirmar pré-requisito upstream `007` (`shared` foundation).
2. Concluir **Phase 1 (Setup)** (`T001`–`T005`).
3. Concluir **Phase 2 (Foundational)** (`T006`–`T030`) — desbloqueia todas as stories e já expõe `CryptoMarketDataPort`, `RadarSnapshotQueryPort`, `RadarCycleCompletedEvent` e `IndicadoresLayout` para `001`, `003`, `005` e `006`.
4. Concluir **Phase 3 (User Story 1 — MVP)** (`T031`–`T041`).
5. **STOP & VALIDATE**: Executar testes unitários, `MockMvc` OWASP/SQLi, WireMock macro e Vitest de US1; validar cenários V1 e V2 de `quickstart.md`.

### Incremental Delivery

1. **Setup + Foundational** (`T001`–`T030`) → Fundação Top 250 + TimescaleDB + motor AND + `IndicadoresLayout` prontos.
2. **+ US1 (P1 🎯 MVP)** (`T031`–`T041`) → Cabeçalho macro, `BTC x ALT`, `Performance`, filtros AND, `Tela cheia` e `QuickChartModal` unificado.
3. **+ US2 (P1)** (`T042`–`T047`) → `Tendências`, `RSI` (8 colunas + fronteiras `30`/`70`) e `Stoch` (Rápido/Lento).
4. **+ US3 (P2)** (`T048`–`T054`) → `Supertrend` (empate), `Volume de Atenção >= 2×`, `MACD Signal` (stablecoins) e `Bollinger` (+ overlay inline).
5. **+ US4 (P2)** (`T055`–`T061`) → `SMA`, `EMA` (`EMA 12x50` multi-TF) e `Suportes e Resistências` (Pivot Points `S1–S3`/`R1–R3` + cópia 1 clique).
6. **+ US5 (P3)** (`T062`–`T065`) → Favoritos unificados (`001` ↔ `002`) + continuidade de navegação sem erros.
7. **+ Phase 8 (Polish)** (`T066`–`T070`) → Testcontainers TimescaleDB, Outbox, ArchUnit/Modulith, auditoria visual `DESIGN.md`/`impeccable` e `quickstart.md` completo.

---

## Summary & Traceability

- **Total de tarefas**: `70` (`T001`–`T070`, zero lacunas, zero duplicatas)
- **Distribuição por fase**:
  - Phase 1 (Setup): `5` (`T001`–`T005`)
  - Phase 2 (Foundational): `25` (`T006`–`T030`)
  - Phase 3 (US1 — P1 MVP): `11` (`T031`–`T041`)
  - Phase 4 (US2 — P1): `6` (`T042`–`T047`)
  - Phase 5 (US3 — P2): `7` (`T048`–`T054`)
  - Phase 6 (US4 — P2): `7` (`T055`–`T061`)
  - Phase 7 (US5 — P3): `4` (`T062`–`T065`)
  - Phase 8 (Polish): `5` (`T066`–`T070`)
- **Tarefas paralelizáveis `[P]`**: `46`
- **Escopo MVP sugerido**: `Phase 1 + Phase 2 + Phase 3 (US1)` (`41` tarefas)
