# Contratos Internos Spring Modulith: Núcleo Compartilhado (`shared`) e Módulo `platform` (`007`)

**Módulos**:
- `com.cryptostocks.shared` — `@ApplicationModule(type = ApplicationModule.Type.OPEN)` (núcleo técnico transversal consumido por todos os 7 módulos de domínio, exportando o conjunto canônico de portas e eventos: `OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `AssetDirectoryPort`, `TextSanitizerPort`, `SafeHttpClientPort`, `AiAnalysisPort`)
- `com.cryptostocks.platform` — `@ApplicationModule(displayName = "Platform Shell, Social, News & Deep Chart", allowedDependencies = {"shared"})` implementando `CurrencyPreferencePort` via Inversão de Dependência (DIP) e expondo exclusivamente `@NamedInterface("api")` em `com.cryptostocks.platform.api`

```java
// com/cryptostocks/shared/package-info.java
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package com.cryptostocks.shared;

// com/cryptostocks/platform/package-info.java
@org.springframework.modulith.ApplicationModule(
    displayName = "Platform Shell, Social, News & Deep Chart",
    allowedDependencies = {"shared"}
)
package com.cryptostocks.platform;
```

**Regras Arquiteturais Verificadas por `ApplicationModules.verify()` e `ArchUnit`**:
1. Nenhum módulo de domínio (`portfolio`, `radar`, `monitor`, `stocks`, `bubble`, `technicalanalysis`, `platform`) pode importar `domain`, `application` ou `adapter` de outro módulo.
2. Toda comunicação inter-módulos ocorre exclusivamente via interfaces públicas em `com.cryptostocks.shared.port.*`, tipos canônicos em `com.cryptostocks.shared.domain.*`, eventos em `com.cryptostocks.shared.event.*` ou APIs nomeadas `com.cryptostocks.<modulo>.api.*`.
3. Todas as assinaturas utilizam Java 25 `record`, `sealed interface`, `BigDecimal` (ZERO `double`/`float`) e `Instant` (UTC) — jamais entidades JPA (`@Entity`).

---

## 1. Objetos de Valor Canônicos de `com.cryptostocks.shared.domain`

```java
package com.cryptostocks.shared.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OwnerId(UUID value) {
    public static final OwnerId DEFAULT_INSTANCE_OWNER =
        new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
}

public enum CurrencyCode { USD, BRL, EUR }

public enum MarketType { CRYPTO, US_STOCK, B3_STOCK, ETF, INDEX }

public record AssetSymbol(String value) {
    // Validado no construtor compacto: uppercase [A-Z0-9._-]{1,24}
}

public record Money(BigDecimal amount, CurrencyCode currency) {
    public static final MathContext FINANCIAL_CONTEXT = new MathContext(20, RoundingMode.HALF_EVEN);
}

public record QuotePairResolution(
    AssetSymbol symbol,
    MarketType marketType,
    CurrencyCode requestedCurrency,
    CurrencyCode resolvedCurrency,
    String pairLabel,              // ex.: "POPCAT/USD", "PETR4/BRL"
    boolean fallbackToUsdApplied,
    String noticePtBr              // null quando não houve fallback; mensagem explícita quando fallback -> USD
) {}

public enum DataFreshnessStatus { FRESH, STALE, PARTIAL, UNAVAILABLE }

public record PageResult<T>(
    List<T> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    Instant asOf,
    boolean stale,
    DataFreshnessStatus dataStatus,
    CurrencyCode currency
) {}
```

---

## 2. Portas Públicas do Núcleo `com.cryptostocks.shared.port`

### 2.1 `OwnerContextPort` (Titularidade Fase 1 → Fase 2 com Java 25 `ScopedValue`)
Consumido por: **todos os 7 módulos** (e pelo `RlsJpaTransactionManager`).

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.OwnerId;
import java.util.function.Supplier;

public interface OwnerContextPort {
    /**
     * Retorna o OwnerId vinculado ao ScopedValue da requisição/job atual.
     * Fase 1: DEFAULT_INSTANCE_OWNER (00000000-0000-0000-0000-000000000001).
     * Fase 2: UUID extraído do Principal/JWT OAuth2/OIDC sem alterar chamadores.
     */
    OwnerId currentOwner();

    /**
     * Executa uma operação sob um OwnerId explícito (usado por filtros HTTP e jobs assíncronos).
     */
    <T> T runAs(OwnerId ownerId, Supplier<T> action);
}
```

### 2.2 `CurrencyPreferencePort` (Moeda Global `USD` Padrão + Resolvedor Anti-Redirecionamento `BRL`)
Implementado por: **`platform`** (sobre `pl_global_preference` + leitura de pares via `AssetDirectoryPort`).  
Consumido por: **`portfolio` (`001`)**, **`radar` (`002`)**, **`monitor` (`003`)** e **`platform` (`007`)** (opcional em **`stocks` (`004`)**, **`bubble` (`005`)** e **`technicalanalysis` (`006`)**, que operam com moedas nativas de mercado `USD`/`BRL`).

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.*;
import java.time.ZoneId;

public interface CurrencyPreferencePort {
    CurrencyCode currentPreferredCurrency();

    ZoneId currentDisplayZoneId();

    void updatePreferredCurrency(CurrencyCode currency);

    /**
     * Garante 0% de redirecionamento acidental para pares BRL.
     * Se moeda configurada == USD -> sempre USD.
     * Se BRL/EUR e ativo possuir par líquido compatível -> usa a moeda solicitada.
     * Caso contrário -> aplica USD como referência com fallbackToUsdApplied=true e aviso explícito.
     */
    QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType);

    QuotePairResolution resolveQuotePair(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency
    );
}
```

### 2.3 `AiAnalysisPort` (IA Multimodal Gratuita/Local + Texto Estruturado com Fallback Determinístico)
Implementado em: `shared/adapter/ai` (`RoutingAiAnalysisAdapter` → `GeminiAiAdapter` [Spring AI 2.0.2 `gemini-2.5-flash`] / `OllamaAiAdapter` [`qwen2.5vl:7b` / `gemma3:12b`]).  
Consumido por: **`stocks` (`004`)**, **`technicalanalysis` (`006`)**, **`platform` (`007` — Deep Chart)**.

```java
package com.cryptostocks.shared.port;

import java.math.BigDecimal;
import java.util.List;

public interface AiAnalysisPort {

    /**
     * Leitura multimodal sob demanda de imagem de gráfico já sanitizada (Deep Chart - 007).
     * DEVE ser chamada exclusivamente FORA de transações @Transactional.
     */
    ChartVisionResult analyzeChartImage(ChartVisionRequest request);

    /**
     * Síntese textual estruturada opcional para 004 (Stocks) e 006 (Análise Técnica),
     * sempre acompanhada de fallback determinístico obrigatório no módulo chamador.
     */
    TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request);

    record ChartVisionRequest(
        byte[] sanitizedImageBytes,
        String sanitizedMimeType,       // estritamente "image/png" ou "image/jpeg"
        String marketHint,              // "AUTO", "CRYPTO", "STOCK"
        String locale                   // "pt-BR"
    ) {}

    sealed interface ChartVisionResult permits
        ChartVisionResult.Success,
        ChartVisionResult.PartialNoPriceScale,
        ChartVisionResult.RejectedNotChart,
        ChartVisionResult.RejectedUnreadable,
        ChartVisionResult.QuotaExceeded,
        ChartVisionResult.ProviderUnavailable {

        record PriceRegion(BigDecimal priceLow, BigDecimal priceHigh, String note) {}
        record ObservedPattern(String name, String description, String confidenceLabel) {}

        record Success(
            String detectedSymbol,
            String detectedTimeframe,
            String predominantTrend,        // BULLISH | BEARISH | SIDEWAYS | INCONCLUSIVE
            List<ObservedPattern> patterns,
            List<PriceRegion> supportRegions,
            List<PriceRegion> resistanceRegions,
            String technicalSummary,
            String providerName,
            String modelName
        ) implements ChartVisionResult {}

        record PartialNoPriceScale(
            String detectedSymbol,
            String detectedTimeframe,
            String predominantTrend,
            List<ObservedPattern> patterns,
            String technicalSummary,
            String partialScaleNotice,
            String providerName,
            String modelName
        ) implements ChartVisionResult {}

        record RejectedNotChart(String reasonPtBr, String guidancePtBr) implements ChartVisionResult {}
        record RejectedUnreadable(String reasonPtBr, String guidancePtBr) implements ChartVisionResult {}
        record QuotaExceeded(String messagePtBr, int retryAfterSeconds, String providerName) implements ChartVisionResult {}
        record ProviderUnavailable(String messagePtBr, String providerName) implements ChartVisionResult {}
    }

    record TextSynthesisRequest(
        String moduleKey,
        String promptTemplateKey,
        String groundedFactsJson,
        String locale
    ) {}

    sealed interface TextSynthesisResult permits
        TextSynthesisResult.Generated,
        TextSynthesisResult.UnavailableFallbackRequired {

        record Generated(String contentPtBr, String providerName, String modelName) implements TextSynthesisResult {}
        record UnavailableFallbackRequired(String reasonCode) implements TextSynthesisResult {}
    }
}
```

### 2.4 `SafeHttpClientPort` (Cliente HTTP Anti-SSRF + Resilience4j + Parser XML/RSS Anti-XXE)
Implementado em: `shared/adapter/security` (`SafeOutboundHttpClient` com `OutboundUrlValidator`, `RestClient` e `Resilience4j`).  
Consumido por: **todos os adaptadores de saída HTTP** (`radar`, `stocks`, `bubble`, `platform`, `shared`).

```java
package com.cryptostocks.shared.port;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

public interface SafeHttpClientPort {
    /**
     * Valida host contra allowlist SSRF, resolve DNS bloqueando IPs privados/loopback/metadata,
     * desabilita redirects automáticos, aplica CircuitBreaker/TimeLimiter/Retry e impõe teto de payload.
     */
    HttpResponsePayload get(
        String sourceKey,
        URI targetUri,
        Map<String, String> headers,
        Duration readTimeout,
        int maxPayloadBytes
    );

    /**
     * Garante parsing XML/RSS/Atom com DOCTYPE e entidades externas desabilitadas (anti-XXE).
     */
    void assertAllowedExternalLink(String candidateUrl);

    record HttpResponsePayload(
        int statusCode,
        byte[] body,
        Map<String, String> responseHeaders,
        String etag,
        String lastModified
    ) {}
}
```

### 2.5 `TextSanitizerPort` (Sanitização OWASP Anti-XSS, Normalização Unicode e Anti-Log Injection)
Implementado em: `shared/adapter/security` (`OwaspTextSanitizerAdapter` com **OWASP Java HTML Sanitizer `20261110.1`**).  
Consumido por: **todos os 7 módulos** (anotações do Portfólio, nomes de carteiras/alertas, notícias, perfis sociais e textos de saída do Deep Chart).

```java
package com.cryptostocks.shared.port;

public interface TextSanitizerPort {
    /** Remove 100% de HTML/scripts, caracteres de controle e normaliza Unicode NFC. */
    String toStrictPlainText(String rawInput, int maxLength);

    /** Remove CR/LF e sequências de controle para uso seguro em logs estruturados. */
    String sanitizeForLog(String rawValue);

    /** Valida e normaliza URL externa estritamente https:// (rejeita javascript:/data:/vbscript:). */
    String sanitizeExternalHttpsUrl(String rawUrl);

    /** Remove linguagem imperativa consultiva ou rejeita saída que viole o Princípio VI (Gate G8). */
    String enforceNonAdvisoryTone(String text);
}
```

### 2.6 `AssetDirectoryPort` (Catálogo Canônico de Ativos e Pares)
Implementado em: `shared` (sobre `sh_assets`, `V003`). Consumido por `platform` (`Social` e `Notícias`), `portfolio` (`001`) e `radar` (`002`) para associar ativos citados, resolver metadados do catálogo canônico e verificar `available_quote_currencies` sem acoplamento SQL a `sh_assets`.

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.*;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AssetDirectoryPort {
    Optional<AssetDescriptor> findById(UUID assetId);
    Map<UUID, AssetDescriptor> findAllByIds(Collection<UUID> assetIds);
    Optional<AssetDescriptor> findBySymbolAndMarket(AssetSymbol symbol, MarketType marketType);
    Optional<AssetDescriptor> findByAliasOrSymbol(String rawToken);
    AssetDescriptor findOrRegisterAsset(MarketType marketType, String symbol, String name, String externalProviderId);

    record AssetDescriptor(
        UUID id,
        AssetSymbol symbol,
        MarketType marketType,
        String displayName,
        CurrencyCode primaryQuoteCurrency,
        Set<CurrencyCode> availableQuoteCurrencies
    ) {}
}
```

### 2.7 `FxRatePort` (Taxas de Câmbio Spot e Históricas `USD`/`BRL`/`EUR`)
Implementado em: `shared` (sobre `sh_fx_rates` e hipertabela `sh_fx_rate_history`, `V003`, com ingestão única via AwesomeAPI + fallback Frankfurter/ECB e cache Caffeine).  
Consumido por: **`portfolio` (`001`)**, **`radar` (`002`)** e **`stocks` (`004`)** — garantindo **zero chamadas externas duplicadas** de câmbio.

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface FxRatePort {
    /**
     * Retorna a taxa de câmbio spot mais recente entre duas moedas (ex.: USD -> BRL),
     * com variação diária percentual (para o cabeçalho macro de 004 Stocks) e flag stale.
     */
    FxRateSnapshot getLatestRate(CurrencyCode baseCurrency, CurrencyCode quoteCurrency);

    /**
     * Retorna a taxa histórica de fechamento mais próxima na data civil informada
     * (suporte a aportes retroativos em 001 Portfolio).
     */
    Optional<FxRateSnapshot> getHistoricalRate(
        CurrencyCode baseCurrency,
        CurrencyCode quoteCurrency,
        LocalDate referenceDate
    );

    record FxRateSnapshot(
        CurrencyCode baseCurrency,
        CurrencyCode quoteCurrency,
        BigDecimal rate,               // NUMERIC(20,8) — nunca double/float
        BigDecimal dailyChangePct,     // NUMERIC(10,4), nullable em consultas históricas
        String sourceProvider,
        Instant asOf,
        boolean stale
    ) {}
}
```

### 2.8 `FavoritePort` (Favoritos Unificados Escopados por `owner_id` + RLS)
Implementado em: `shared` (sobre `sh_user_favorites`, `V006`, com `FORCE ROW LEVEL SECURITY` sob `app_user` e publicação de `FavoriteToggledEvent` no Outbox).  
Consumido por: **`portfolio` (`001`)** e **`radar` (`002`)** — garantindo sincronização instantânea de favoritos Cripto entre Portfólio e Radar **sem criar dependência cíclica** `portfolio <-> radar`.

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FavoritePort {
    List<FavoriteEntry> listFavorites(MarketType marketType);

    Set<AssetSymbol> listFavoriteSymbols(MarketType marketType);

    boolean isFavorite(MarketType marketType, AssetSymbol symbol);

    /** Idempotente: adiciona favorito para o owner_id ativo e publica FavoriteToggledEvent. */
    FavoriteEntry addFavorite(MarketType marketType, AssetSymbol symbol);

    /** Idempotente: adiciona favorito por assetId (usado por 001 portfolio /favorites/{assetId}) e publica FavoriteToggledEvent. */
    FavoriteEntry addFavoriteByAssetId(MarketType marketType, UUID assetId);

    /** Idempotente: remove favorito do owner_id ativo e publica FavoriteToggledEvent. */
    void removeFavorite(MarketType marketType, AssetSymbol symbol);

    /** Idempotente: remove favorito por assetId (usado por 001 portfolio /favorites/{assetId}) e publica FavoriteToggledEvent. */
    void removeFavoriteByAssetId(MarketType marketType, UUID assetId);

    record FavoriteEntry(
        UUID assetId,
        MarketType marketType,
        AssetSymbol symbol,
        String displayName,
        Instant createdAt
    ) {}
}
```

---

## 3. Eventos de Domínio Públicos (`com.cryptostocks.shared.event`)

Publicados via Spring Modulith `ApplicationEventPublisher` e persistidos no *Transactional Outbox* (`event_publication`):

```java
package com.cryptostocks.shared.event;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;
import java.util.UUID;

public record PreferencesUpdatedEvent(
    OwnerId ownerId,
    CurrencyCode previousCurrency,
    CurrencyCode newCurrency,
    String lastActiveModule,
    Instant occurredAt
) {}

public record FavoriteToggledEvent(
    OwnerId ownerId,
    UUID assetId,
    MarketType marketType,
    AssetSymbol symbol,
    boolean favorited,
    Instant occurredAt
) {}

public record SocialCycleCompletedEvent(
    int rankedAssetsCount,
    int degradedSourcesCount,
    Instant snapshotAt
) {}

public record NewsCycleCompletedEvent(
    int ingestedItemsCount,
    int totalCatalogSize,
    Instant fetchedAt
) {}
```

*(Nota: `com.cryptostocks.shared.event` publica exclusivamente eventos transversais de preferências, favoritos e ciclos do núcleo/plataforma. O módulo `platform` mantém `allowedDependencies = {"shared"}` e não consome eventos específicos de outros módulos de domínio.)*

---

## 4. API Pública Nomeada do Módulo `platform` (`com.cryptostocks.platform.api`)

Anotada com `@NamedInterface("api")` para acesso controlado caso outro módulo necessite consultar preferências ou catálogo de navegação em processo:

```java
package com.cryptostocks.platform.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;
import java.util.List;

public interface PlatformPreferenceApi {
    GlobalPreferenceView getGlobalPreferences(OwnerId ownerId);

    record GlobalPreferenceView(
        CurrencyCode preferredCurrency,
        String lastActiveModule,
        String displayTimezone,
        Instant updatedAt
    ) {}
}

public interface PlatformNavigationApi {
    List<NavigationModuleView> getNavigationTree();

    record NavigationModuleView(
        String moduleKey,
        String parentKey,
        String labelPtBr,
        String routePath,
        int displayOrder,
        boolean defaultLanding,
        String availabilityStatus,   // AVAILABLE | FUTURE_EXTENSION
        String futureNoticePtBr
    ) {}
}
```

---

## 5. Matriz de Consumo Inter-Módulos (Verificação de Zero Ciclos — Gate G1)

| Módulo Consumidor | Portas Consumidas de `shared` (+ `Clock` UTC) | Portas/Eventos de `platform` ou `shared.event` | Dependência Reversa de `platform`? |
|---|---|---|---|
| `portfolio` (`001`) | `OwnerContextPort`, `CurrencyPreferencePort`, `FxRatePort`, `FavoritePort`, `AssetDirectoryPort`, `TextSanitizerPort` | Escuta `PreferencesUpdatedEvent` e `FavoriteToggledEvent` (`shared.event`) | **Não** (zero ciclo) |
| `radar` (`002`) | `OwnerContextPort`, `CurrencyPreferencePort`, `FxRatePort`, `FavoritePort`, `AssetDirectoryPort`, `SafeHttpClientPort`, `TextSanitizerPort` | Escuta `FavoriteToggledEvent` (`shared.event`); nenhuma direta de `platform` | **Não** (zero ciclo) |
| `monitor` (`003`) | `OwnerContextPort`, `CurrencyPreferencePort`, `TextSanitizerPort` | Nenhuma direta | **Não** (zero ciclo) |
| `stocks` (`004`) | `OwnerContextPort`, `FxRatePort`, `AiAnalysisPort`, `SafeHttpClientPort`, `TextSanitizerPort` *(e `CurrencyPreferencePort` opcional — mercado EUA nativo em `USD`)* | Nenhuma direta | **Não** (zero ciclo) |
| `bubble` (`005`) | `OwnerContextPort`, `SafeHttpClientPort`, `TextSanitizerPort` *(e `CurrencyPreferencePort` opcional — moedas nativas `USD`/`BRL` por mercado)* | Nenhuma direta | **Não** (zero ciclo) |
| `technicalanalysis` (`006`) | `OwnerContextPort`, `AiAnalysisPort`, `TextSanitizerPort` *(e `CurrencyPreferencePort` opcional — lote diário nativo em `USD`)* | Nenhuma direta | **Não** (zero ciclo) |
| `platform` (`007`) | `OwnerContextPort`, `AiAnalysisPort`, `SafeHttpClientPort`, `TextSanitizerPort`, `AssetDirectoryPort` | Implementa `CurrencyPreferencePort`, publica `PreferencesUpdatedEvent` / `SocialCycleCompletedEvent` / `NewsCycleCompletedEvent` e expõe `platform.api` | N/A |

**Garantia Acíclica**: `platform` (`@ApplicationModule(displayName = "Platform Shell, Social, News & Deep Chart", allowedDependencies = {"shared"})`) implementa a porta `CurrencyPreferencePort` definida em `shared` (Inversão de Dependência — DIP), e `shared` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`) exporta exatamente as portas e eventos canônicos transversais consumidos em `001`–`007`: `OwnerContextPort`, `FavoritePort`, `FavoriteToggledEvent`, `CurrencyPreferencePort`, `FxRatePort`, `AssetDirectoryPort`, `TextSanitizerPort`, `SafeHttpClientPort` e `AiAnalysisPort`. Assim, os módulos `001`–`006` dependem de `shared` (e, quando aplicável, das APIs unidirecionais de mercado) e **nunca** criam ciclos nem importam internos de `platform`, assegurando aprovação limpa em `ApplicationModules.verify()`.

---

## 6. Fronteiras de Dados e Fontes Únicas da Verdade (Quotes/OHLCV e Notícias)

1. **Cotações Spot e Histórico OHLCV (ZERO Duplicação em `shared`)**:
   - `shared` (`V001`–`V009`) detém exclusivamente infraestrutura transversal (`event_publication` em `V002`, catálogo `sh_assets` e câmbio `sh_fx_rates` em `V003`, funções auxiliares RLS `app.current_owner_id` e seed de referência em **`V004__shared_rls_helpers_and_reference_seed.sql`**, saúde de fontes `sh_data_source_status` em `V005` e favoritos unificados `sh_user_favorites` em `V006`).
   - As únicas Fontes da Verdade (*Single Sources of Truth*) para cotações e OHLCV pertencem aos módulos de mercado:
     - **`002 radar`**: `rd_ohlcv_candle` e snapshots de criptomoedas, expostos via `com.cryptostocks.radar.api.CryptoMarketDataPort`;
     - **`004 stocks`**: `st_stock_quote_snapshot` e `st_stock_ohlcv_daily`, expostos via `com.cryptostocks.stocks.api.UsStocksMarketDataPort`;
     - **`005 bubble`**: `bb_b3_quote_snapshot` (cotações de ações B3).
2. **Fronteira Explícita de Notícias (`007 platform` vs `004 stocks`)**:
   - **`pl_news_item` (`007 platform`)** ingere exclusivamente o **feed unificado macro & cripto** (RSS/Atom direto de publishers cripto/macro com XXE desabilitado + Finnhub `/news?category=general,crypto`).
   - **`st_stock_news` (`004 stocks`)** é a proprietária exclusiva de **notícias corporativas e específicas por ticker de ações dos EUA** via Finnhub `/company-news` + SEC EDGAR 8-K.
   - **ZERO coleta duplicada** dos mesmos feeds RSS/Atom ou fontes corporativas entre `004` e `007`.
