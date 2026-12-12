# Contratos Inter-Módulos Spring Modulith: `com.cryptostocks.radar`

**Feature**: `002-radar-cripto`  
**Módulo**: `com.cryptostocks.radar` (`@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})`)  
**Interface Pública Nomeada**: `com.cryptostocks.radar.api` (`@NamedInterface("api")` em `com.cryptostocks.radar.api/package-info.java`)  
**Regra Constitucional (Princípio I — Gate G1)**: Toda comunicação entre `radar` e outros módulos (`portfolio`, `monitor`, `bubble`, `technicalanalysis`, `platform`, `shared`) ocorre **exclusivamente** por meio das interfaces públicas em `com.cryptostocks.radar.api` e eventos assíncronos no **Spring Modulith Event Publication Registry** (Transactional Outbox). O módulo `radar` depende **estritamente** do kernel aberto `shared` (`allowedDependencies = {"shared"}`), com **zero** dependência direta sobre `001 portfolio` ou `007 platform`. É **estritamente proibido** importar entidades JPA, repositórios, serviços internos ou realizar `JOIN`/FK SQL entre módulos.

### Declarações Canônicas de Módulo (`package-info.java`)

```java
// backend/src/main/java/com/cryptostocks/radar/package-info.java
@org.springframework.modulith.ApplicationModule(
    displayName = "Radar Crypto",
    allowedDependencies = {"shared"}
)
package com.cryptostocks.radar;
```

```java
// backend/src/main/java/com/cryptostocks/radar/api/package-info.java
@org.springframework.modulith.NamedInterface("api")
package com.cryptostocks.radar.api;
```

---

## 1. Mapa de Colaboração Inter-Módulos (Grafo Acíclico / DAG)

```mermaid
flowchart LR
    RADAR["002 radar<br/>(Proprietário Top 250 Cripto)<br/>@NamedInterface('api')"]
    PORTFOLIO["001 portfolio"]
    MONITOR["003 monitor"]
    BUBBLE["005 bubble"]
    TA["006 technicalanalysis"]
    SHARED["shared (OPEN kernel)"]

    RADAR -- "RadarCycleCompletedEvent<br/>(Outbox a cada 5 min)" --> MONITOR
    RADAR -- "RadarCycleCompletedEvent<br/>RadarMacroUpdatedEvent (Outbox)" --> PORTFOLIO
    MONITOR -- "RadarSnapshotQueryPort<br/>(0 API calls)" --> RADAR
    PORTFOLIO -- "CryptoMarketDataPort<br/>RadarSnapshotQueryPort (cotações 60s + trend + sentimento)" --> RADAR
    BUBBLE -- "CryptoMarketDataPort (Top 250 30m, 0 API calls)" --> RADAR
    TA -- "CryptoMarketDataPort (OHLCV 1d lote 07:00, 0 API calls)" --> RADAR
    RADAR -- "OwnerContextPort, FavoritePort, FavoriteToggledEvent<br/>CurrencyPreferencePort, FxRatePort, SafeHttpClientPort<br/>AssetDirectoryPort, TextSanitizerPort, Clock" --> SHARED
    PORTFOLIO -- "FavoritePort, FavoriteToggledEvent (unificados)" --> SHARED
```

---

## 2. Eventos de Domínio Publicados por `com.cryptostocks.radar.api`

### 2.1 `RadarCycleCompletedEvent`
Publicado dentro da fronteira `@Transactional` ao final de cada ciclo de cálculo de 5 minutos (`COMPLETED` ou `PARTIAL_DEGRADED`), persistido automaticamente pelo **Spring Modulith Event Publication Registry** (`event_publication`) para entrega garantida *at-least-once*.

```java
package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RadarCycleCompletedEvent(
    UUID cycleId,
    Instant asOf,
    int assetsProcessed,
    int assetsDegraded,
    boolean stale,
    RadarFreshnessStatus freshnessStatus,
    List<String> updatedSymbols
) {}
```

- **Consumidores autorizados**:
  - `com.cryptostocks.monitor` (`@ApplicationModuleListener`): dispara avaliação de filtros pré-configurados e alertas personalizados sobre os snapshots recém-calculados sem nenhuma chamada HTTP externa.
  - Listeners internos do próprio `radar`: evicção determinística do cache L1 Caffeine `radar:query`.
- **Idempotência**: consumidores devem usar `cycleId` como chave de deduplicação para tratar reentregas do outbox sem gerar alertas duplicados.

### 2.2 `RadarMacroUpdatedEvent`
Publicado a cada atualização bem-sucedida (ou degradada) do ciclo macro de 15 minutos.

```java
package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.Set;

public record RadarMacroUpdatedEvent(
    Instant updatedAt,
    Set<MacroIndicatorKey> refreshedIndicators,
    Set<MacroIndicatorKey> degradedIndicators
) {}
```

- **Consumidores autorizados**: `com.cryptostocks.portfolio` (invalidação opcional de cache de sentimento BTC), cache interno `radar:macro`.

---

## 3. Portas Públicas de Leitura Expostas por `com.cryptostocks.radar.api`

### 3.1 `RadarSnapshotQueryPort`
Fornece acesso de leitura imutável e sem estado aos indicadores técnicos consolidados das Top 250 criptomoedas e ao resumo macro.

```java
package com.cryptostocks.radar.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RadarSnapshotQueryPort {

    /**
     * Retorna todos os snapshots atuais do universo ativo (Top 250, incluindo stablecoins).
     * Consumidor principal: 003 monitor (avaliação de alertas no ciclo de 5 min).
     */
    List<RadarAssetSnapshotView> findAllCurrentSnapshots();

    /**
     * Retorna o snapshot técnico atual de um símbolo específico (ex.: "BTC", "SOL", "USDT").
     * Consumidores: 001 portfolio (tendência de curto prazo), 003 monitor (detalhe de alerta).
     */
    Optional<RadarAssetSnapshotView> findCurrentSnapshotBySymbol(String symbol);

    /**
     * Retorna snapshots para um conjunto explícito de símbolos.
     * Consumidor: 001 portfolio (enriquecimento em lote da carteira cripto).
     */
    List<RadarAssetSnapshotView> findCurrentSnapshotsBySymbols(Collection<String> symbols);

    /**
     * Retorna os 4 indicadores do cabeçalho macro (Sentimento BTC, Dominância BTC, USD, Ouro).
     * Consumidor: 001 portfolio (sentimento BTC) e UI do Radar.
     */
    RadarMacroSummaryView getCurrentMacroSummary();

    /**
     * Retorna série consolidada de gráfico inline (OHLCV + Volume + RSI-14/Média RSI) já convertida
     * na moeda solicitada (`USD` padrão) e com precisão decimal adaptativa.
     * Consumidor principal: 003 monitor (quick-chart compartilhado sem duplicar cálculos de RSI/OHLCV).
     */
    Optional<RadarInlineChartView> findInlineChartData(
        String symbol,
        RadarTimeframe timeframe,
        CurrencyCode currency,
        int limit
    );
}
```

#### DTO Imutável `RadarAssetSnapshotView` (Zero `double`/`float`)
Contém exclusivamente tipos imutáveis (`String`, `boolean`, `int`, `BigDecimal`, `Instant` e enums públicos):
- **Identidade e liquidez**: `symbol`, `name`, `isStablecoin`, `marketCapRank`, `currentPriceUsd`, `marketCapUsd`, `volume24hUsd`, `priceDecimalPlaces`, `freshnessStatus`, `asOf`.
- **BTC x ALT & Performance / Variações Intradiárias**: `btcRel1h`, `btcRel1d`, `btcRel7d`, `btcRel30d`, `btcRel120d`, `priceChange1hPct`, `priceChange4hPct`, `perf1d`, `perf1w`, `perf1m`, `perf3m`, `perf6m`, `perf1y`.
- **Tendências**: `trend1h`, `trend1hTransition`, `trendShortTerm`, `trendMediumTerm`, `trendLongTerm`, `trendShortTransition`, `trendMediumTransition`, `trendLongTransition`.
- **Osciladores**: `rsi1h`, `rsiMa1h`, `rsi4h`, `rsiMa4h`, `rsi1d`, `rsiMa1d`, `rsi1w`, `rsiMa1w`, `rsi1hZone`, `rsi4hZone`, `rsi1dZone`, `rsi1wZone`, `stochFastValue`, `stochFastStatus`, `stochSlowValue`, `stochSlowStatus`.
- **Supertrend**: `supertrend1hDir`, `supertrend1hFlipPriceUsd`, `supertrend4hDir`, `supertrend4hFlipPriceUsd`, `supertrend1dDir`, `supertrend1dFlipPriceUsd`, `supertrend1wDir`, `supertrend1wFlipPriceUsd`.
- **Volume de Atenção, MACD, Bollinger**: `dailySignedChangePct`, `avg10dAbsChangePct`, `attentionVolumeRatio`, `attentionVolumeTriggered`, `attentionVolumeDirection`, `macdLine`, `macdSignalLine`, `macdStatus`, `bbUpperPriceUsd`, `bbMiddlePriceUsd`, `bbLowerPriceUsd`, `bbUpperPosition`, `bbLowerPosition`.
- **SMA/EMA & Pivot Points**: `sma9Vs12`, `sma9Vs26`, `sma9Vs50`, `sma9Vs100`, `ema9Vs12`, `ema9Vs26`, `ema9Vs50`, `ema9Vs100`, `ema12Vs501h`, `ema12Vs504h`, `ema12Vs501d`, `pivotPointUsd`, `support1Usd`, `support2Usd`, `support3Usd`, `resistance1Usd`, `resistance2Usd`, `resistance3Usd`.

*(Qualquer métrica sem histórico suficiente retorna `null` no DTO, jamais `0`.)*

#### DTO Imutável `RadarInlineChartView` (Reusado por `003 monitor`)
- `RadarInlineChartView(String symbol, String name, int marketCapRank, RadarTimeframe timeframe, CurrencyCode currency, int priceDecimalPlaces, List<InlineChartCandleView> candles, List<InlineChartRsiPointView> rsiSeries, RadarFreshnessStatus freshnessStatus, boolean stale, Instant asOf)`
- `InlineChartCandleView(Instant openTime, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, BigDecimal volume)`
- `InlineChartRsiPointView(Instant time, BigDecimal rsi, BigDecimal rsiMa)` *(ambos `BigDecimal` anuláveis quando histórico `< 15` / `< 28` barras)*

---

### 3.2 `CryptoMarketDataPort`
Fornece cotações spot (cadência 60s), catálogo Top 250 e séries históricas OHLCV persistidas em `rd_ohlcv_candle` para os módulos consumidores — garantindo **zero chamadas duplicadas** a Binance ou CoinGecko.

```java
package com.cryptostocks.radar.api;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CryptoMarketDataPort {

    /**
     * Retorna cotações spot mais recentes (ciclo 60s) para símbolos solicitados.
     * Consumidor: 001 portfolio (atualização 60s de posições cripto + rank para omissão de sentimento em moedas 2000–3000+).
     */
    List<CryptoQuoteView> getCurrentQuotes(Collection<String> symbols);

    /**
     * Retorna cotações e variações multi-janela (1h, 24h, 7d, 30d) do universo Top 250.
     * Consumidor: 005 bubble (heatmap Top 250 Cripto em cadência 30m sem polling externo extra).
     */
    List<CryptoQuoteView> getTop250Quotes();

    /**
     * Retorna catálogo leve das Top 250 criptomoedas monitoradas (incluindo stablecoins).
     * Consumidores: 001 portfolio (busca/autocomplete), 003 monitor, 006 technicalanalysis.
     */
    List<CryptoAssetSummaryView> getMonitoredUniverse();

    /**
     * Retorna série OHLCV para um símbolo e timeframe (30m sob demanda com cache; 1h/4h/1d/1w do TimescaleDB).
     * Consumidores: 003 monitor (gráfico inline), 006 technicalanalysis (inspeção/geometria).
     */
    List<OhlcvCandleView> getOhlcvCandles(String symbol, RadarTimeframe timeframe, int limit);

    /**
     * Retorna em lote os últimos N candles diários fechados de todas as Top 250 criptos.
     * Consumidor: 006 technicalanalysis (lote diário 07:00 BRT com 0 chamadas HTTP externas!).
     */
    Map<String, List<OhlcvCandleView>> getLatestDailyCandlesBatch(int limitPerAsset);

    /**
     * Busca sentimento/rank de um criptoativo; retorna Optional.empty() para ativos fora da cobertura
     * (ex.: rank 2000–3000+), suportando omissão graciosa exigida em 001 portfolio.
     */
    Optional<CryptoQuoteView> findQuoteBySymbol(String symbol);
}
```

#### Records Públicos Associados (`com.cryptostocks.radar.api`)
- `MacroIndicatorKey` (`BTC_DAILY_SENTIMENT`, `BTC_DOMINANCE`, `USD_TREND`, `GOLD_TREND`)
- `RadarMacroSummaryView(List<RadarMacroIndicatorView> indicators, Instant asOf)`
- `RadarMacroIndicatorView(MacroIndicatorKey key, String label, BigDecimal numericValue, String unit, String classification, BigDecimal changePct24h, RadarFreshnessStatus status, boolean stale, String sourceProvider, Instant sourceAsOf)`
- `CryptoQuoteView(String symbol, String name, boolean isStablecoin, int marketCapRank, BigDecimal priceUsd, BigDecimal marketCapUsd, BigDecimal volume24hUsd, BigDecimal changePct1h, BigDecimal changePct24h, BigDecimal changePct7d, BigDecimal changePct30d, int decimalPlaces, RadarFreshnessStatus status, Instant asOf)`
- `CryptoAssetSummaryView(String symbol, String name, boolean isStablecoin, int marketCapRank, int decimalPlaces)`
- `OhlcvCandleView(Instant openTime, Instant closeTime, BigDecimal openUsd, BigDecimal highUsd, BigDecimal lowUsd, BigDecimal closeUsd, BigDecimal volumeBase, BigDecimal volumeQuoteUsd, boolean closed)`
- `RadarTimeframe` (`M30`, `H1`, `H4`, `D1`, `W1`)
- `RadarFreshnessStatus` (`FRESH`, `STALE`, `UNAVAILABLE`)

---

## 4. Portas e Eventos Consumidos de `com.cryptostocks.shared` (`OPEN`)

O módulo `radar` declara `@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})` com **zero dependência direta sobre `001 portfolio` ou `007 platform`**. Os serviços de aplicação e adaptadores de saída de `radar` consomem **diretamente** as portas canônicas do núcleo aberto `com.cryptostocks.shared.port` (sem wrappers ou nomes-alias redundantes), garantindo paridade exata 1-para-1 com `specs/007-social-noticias-plataforma/contracts/modulith-api.md`:

| Porta Canônica Consumida (`com.cryptostocks.shared.port`) | Assinatura Canônica Exata | Módulo Provedor | Propósito e Garantia de Segurança em `002 radar` |
|---|---|---|---|
| `OwnerContextPort` | `OwnerId currentOwner()`<br>`<T> T runAs(OwnerId ownerId, Supplier<T> action)` | `shared` | Resolve o `OwnerId` ativo via Java 25 `ScopedValue<UUID>` (`DEFAULT_INSTANCE_OWNER` na Fase 1; JWT na Fase 2) para operações de favoritos e moeda preferencial. |
| `FavoritePort` | `List<FavoriteEntry> listFavorites(MarketType marketType)`<br>`Set<AssetSymbol> listFavoriteSymbols(MarketType marketType)`<br>`boolean isFavorite(MarketType marketType, AssetSymbol symbol)`<br>`FavoriteEntry addFavorite(MarketType marketType, AssetSymbol symbol)`<br>`FavoriteEntry addFavoriteByAssetId(MarketType marketType, UUID assetId)`<br>`void removeFavorite(MarketType marketType, AssetSymbol symbol)`<br>`void removeFavoriteByAssetId(MarketType marketType, UUID assetId)` | `shared` (`sh_user_favorites`, `V006` com `owner_id` + `FORCE ROW LEVEL SECURITY`) | Unifica instantaneamente Favoritos Cripto (`MarketType.CRYPTO`) entre `002 radar` e `001 portfolio` (`FR-007`) sem criar dependência cíclica `portfolio <-> radar`. |
| `CurrencyPreferencePort` | `CurrencyCode currentPreferredCurrency()`<br>`ZoneId currentDisplayZoneId()`<br>`QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType)`<br>`QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType, CurrencyCode requestedCurrency)` | `shared` *(implementado por `platform` via DIP)* | Resolve a moeda global preferida (`USD` padrão, `BRL`, `EUR`) e previne redirecionamento acidental para pares `BRL` sem dependência direta de `radar` sobre `platform`. |
| `FxRatePort` | `FxRateSnapshot getLatestRate(CurrencyCode baseCurrency, CurrencyCode quoteCurrency)`<br>`Optional<FxRateSnapshot> getHistoricalRate(CurrencyCode baseCurrency, CurrencyCode quoteCurrency, LocalDate referenceDate)` | `shared` (`sh_fx_rates`, `V003`) | Taxa de câmbio determinística em `BigDecimal` (`NUMERIC(20,8)`) para projeção monetária de preços, `Supertrend`, `S1–S3`/`R1–R3`, filtros em moeda não-USD e gráfico inline. |
| `SafeHttpClientPort` | `HttpResponsePayload get(String sourceKey, URI targetUri, Map<String, String> headers, Duration readTimeout, int maxPayloadBytes)`<br>`void assertAllowedExternalLink(String candidateUrl)` | `shared` | Cliente HTTP `RestClient` endurecido contra SSRF (somente `https://`, allowlist de hosts aprovados, bloqueio de IPs privados/loopback/metadata, `Redirect.NEVER`, timeouts 5s/10s + Resilience4j) usado por todos os adaptadores em `radar/adapter/out/marketdata`. |
| `AssetDirectoryPort` | `Optional<AssetDescriptor> findBySymbolAndMarket(AssetSymbol symbol, MarketType marketType)`<br>`Optional<AssetDescriptor> findByAliasOrSymbol(String rawToken)` | `shared` (`sh_assets`, `V003`) | Resolução canônica de símbolos cripto (`AssetSymbol`, `MarketType.CRYPTO`) e verificação de moedas de cotação disponíveis na delegação de favoritos e projeção de gráfico inline. |
| `TextSanitizerPort` | `String toStrictPlainText(String rawInput, int maxLength)`<br>`String sanitizeForLog(String rawValue)`<br>`String sanitizeExternalHttpsUrl(String rawUrl)`<br>`String enforceNonAdvisoryTone(String text)` | `shared` | Sanitização anti-XSS (`OWASP Java HTML Sanitizer 20261110.1`) de termos de busca e metadados de ativos, sanitização anti-Log Injection e garantia de postura não-consultiva (`FR-027`). |
| `java.time.Clock` | `Clock` (bean UTC injetado por construtor) | `shared` | Relógio determinístico UTC para carimbos `Instant` e testes unitários/integração reproduzíveis. |

### Evento Consumido por `radar` (`com.cryptostocks.shared.event`)
- **`com.cryptostocks.shared.event.FavoriteToggledEvent(OwnerId ownerId, UUID assetId, MarketType marketType, AssetSymbol symbol, boolean favorited, Instant occurredAt)`** (publicado por `shared` sempre que um favorito é marcado ou desmarcado em qualquer módulo):
  - Ouvido via `@ApplicationModuleListener` em `com.cryptostocks.radar.adapter.in.event.FavoriteCacheInvalidationListener` (filtrando `event.marketType() == MarketType.CRYPTO`).
  - Invalida imediatamente entradas do cache L1 `radar:query` correspondentes ao `ownerId` afetado, garantindo `SC-004` (reflexo imediato de favoritos entre Portfólio e todas as 11 telas do Radar).

---

## 5. Garantias Verificadas por `Spring Modulith` + `ArchUnit`

1. `ApplicationModules.of(CryptoStocksApplication.class).verify()` valida que:
   - `com.cryptostocks.radar` declara `@ApplicationModule(displayName = "Radar Crypto", allowedDependencies = {"shared"})` e expõe exclusivamente o pacote `com.cryptostocks.radar.api` anotado com `@NamedInterface("api")` (`com.cryptostocks.radar.api/package-info.java`), permitindo que `001 portfolio`, `003 monitor`, `005 bubble` e `006 technicalanalysis` declarem `allowedDependencies` contendo `"radar :: api"`.
   - Nenhuma classe fora de `com.cryptostocks.radar` importa pacotes internos (`domain`, `application`, `adapter`).
   - O grafo de dependências inter-módulos é **estritamente acíclico (DAG)**: `radar` depende apenas de `shared`, enquanto Favoritos Cripto unificados (`FavoritePort` / `FavoriteToggledEvent` sobre `sh_user_favorites`) e Preferência de Moeda (`CurrencyPreferencePort` via DIP) residem em `com.cryptostocks.shared`, eliminando estruturalmente qualquer ciclo `portfolio <-> radar` ou `platform <-> radar`.
2. **ArchUnit** valida adicionalmente:
   - `com.cryptostocks.radar.domain..` não acessa `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `org.ta4j..` ou `..adapter..`.
   - Zero tipos `double`, `float`, `Double`, `Float` em `com.cryptostocks.radar.domain..` e `com.cryptostocks.radar.api..`.
   - Nenhum `@Entity` referenciado em `com.cryptostocks.radar.adapter.in.web..` ou `com.cryptostocks.radar.api..`.
   - Nenhuma injeção de campo `@Autowired` em `com.cryptostocks.radar..`.
