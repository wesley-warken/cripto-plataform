# Contrato Inter-Módulos Spring Modulith: `com.cryptostocks.technicalanalysis` (`006-analise-tecnica-auto`)

**Módulo**: `com.cryptostocks.technicalanalysis`  
**Declaração de Módulo**: `@ApplicationModule(displayName = "Technical Analysis", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`  
**Interface Pública Nomeada**: `com.cryptostocks.technicalanalysis.api` (`@NamedInterface("api")`)  
**Princípio Governante**: Princípio I (Monólito Modular + Arquitetura Hexagonal) e Princípio IV (Reuso Centralizado sem Chamadas Externas Duplicadas)

---

## 1. Declaração Explícita do Módulo Spring Modulith (`package-info.java`)

### 1.1 Raiz do Módulo (`com/cryptostocks/technicalanalysis/package-info.java`)

```java
@ApplicationModule(
    displayName = "Technical Analysis",
    allowedDependencies = {"shared", "radar :: api", "stocks :: api"}
)
package com.cryptostocks.technicalanalysis;

import org.springframework.modulith.ApplicationModule;
```

### 1.2 Interface Pública Nomeada (`com/cryptostocks/technicalanalysis/api/package-info.java`)

```java
@NamedInterface("api")
package com.cryptostocks.technicalanalysis.api;

import org.springframework.modulith.NamedInterface;
```

> **Regra de Isolamento e Reuso Centralizado**: O módulo `technicalanalysis` **NÃO realiza nenhuma chamada HTTP externa** para APIs de dados de mercado (Binance, CoinGecko, Yahoo Finance, Finnhub, SEC EDGAR). Todo o histórico diário OHLCV e o calendário oficial de pregões dos EUA são consumidos exclusivamente pelas APIs públicas nomeadas dos módulos proprietários (`radar :: api` e `stocks :: api`) e pelas portas canônicas do núcleo aberto `shared` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`), traduzidos por *Anti-Corruption Adapters* em `com.cryptostocks.technicalanalysis.adapter.out.modulith` e `com.cryptostocks.technicalanalysis.adapter.out.ai` para as portas hexagonais internas em `com.cryptostocks.technicalanalysis.application.port.out`.

```mermaid
flowchart LR
    subgraph Shared["shared (@ApplicationModule OPEN)"]
        AI["com.cryptostocks.shared.port.AiAnalysisPort"]
        OWN["com.cryptostocks.shared.port.OwnerContextPort"]
        SAN["com.cryptostocks.shared.port.TextSanitizerPort"]
        CLK["java.time.Clock (UTC)"]
    end

    subgraph Radar["002 radar (@NamedInterface api)"]
        CMP["com.cryptostocks.radar.api.CryptoMarketDataPort"]
    end

    subgraph Stocks["004 stocks (@NamedInterface api)"]
        USMP["com.cryptostocks.stocks.api.UsStocksMarketDataPort"]
    end

    subgraph TA["006 technicalanalysis (@ApplicationModule)"]
        OUT_M["adapter.out.modulith<br/>(RadarCryptoMarketDataAdapter,<br/>StocksUsMarketDataAdapter)"]
        OUT_AI["adapter.out.ai<br/>(SpringAiCommentaryAdapter)"]
        PORTS["application.port.out<br/>(MarketOhlcvProviderPort,<br/>UsMarketCalendarPort,<br/>TechnicalCommentaryAiPort)"]
        APP["application.service"]
        DOM["domain (Pure Java BigDecimal)"]
        API["api (@NamedInterface api:<br/>TechnicalAnalysisMarket,<br/>TechnicalAnalysisBatchSummaryPort,<br/>TechnicalAnalysisBatchPublishedEvent)"]
    end

    CMP --> OUT_M
    USMP --> OUT_M
    AI --> OUT_AI
    OUT_M -. "implements" .-> PORTS
    OUT_AI -. "implements" .-> PORTS
    PORTS --> APP
    OWN --> APP
    SAN --> APP
    CLK --> APP
    APP --> DOM
    APP --> API
```

---

## 2. Separação entre Portas Hexagonais Internas (`006`) e APIs Públicas Externas Consumidas

A tabela abaixo separa explicitamente as **portas de saída internas** pertencentes ao hexágono de `006` (`com.cryptostocks.technicalanalysis.application.port.out`) dos **contratos públicos externos** mantidos pelos módulos provedores (`radar :: api`, `stocks :: api` e `shared`):

| Porta Interna (`006 application.port.out`) | Adaptador em `006` (`adapter.out.*`) | Contrato Público Externo Consumido | Módulo Provedor |
| --- | --- | --- | --- |
| `MarketOhlcvProviderPort` (mercado `CRYPTO`) | `adapter.out.modulith.RadarCryptoMarketDataAdapter` | `com.cryptostocks.radar.api.CryptoMarketDataPort` | `002 radar` (`radar :: api`) |
| `MarketOhlcvProviderPort` (mercado `US_STOCKS`) | `adapter.out.modulith.StocksUsMarketDataAdapter` | `com.cryptostocks.stocks.api.UsStocksMarketDataPort` | `004 stocks` (`stocks :: api`) |
| `UsMarketCalendarPort` | `adapter.out.modulith.StocksUsMarketDataAdapter` | `com.cryptostocks.stocks.api.UsStocksMarketDataPort#getUsMarketSessionStatus` | `004 stocks` (`stocks :: api`) |
| `TechnicalCommentaryAiPort` | `adapter.out.ai.SpringAiCommentaryAdapter` | `com.cryptostocks.shared.port.AiAnalysisPort#synthesizeGroundedText` | `shared` (`OPEN`) |
| `TechnicalAnalysisBatchRepositoryPort`, `AssetAnalysisRepositoryPort` | `adapter.out.persistence.TaPersistenceAdapter` | *(Persistência local exclusiva `ta_*`; zero dependência externa)* | `006 technicalanalysis` |
| *(Consumo transversal direto em `application`/`adapter.in.web`)* | — | `com.cryptostocks.shared.port.OwnerContextPort`, `com.cryptostocks.shared.port.TextSanitizerPort`, `java.time.Clock` | `shared` (`OPEN`) |

---

## 3. Contratos Públicos Externos Consumidos (Assinaturas Canônicas)

### 3.1 Consumido de `002-radar-cripto` (`com.cryptostocks.radar.api`)

Alinhado caractere por caractere a `specs/002-radar-cripto/contracts/modulith-api.md`. Consumido exclusivamente por `com.cryptostocks.technicalanalysis.adapter.out.modulith.RadarCryptoMarketDataAdapter` (chaveado por `String symbol`, nunca por `UUID`):

```java
package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface CryptoMarketDataPort {
    List<CryptoAssetSummaryView> getMonitoredUniverse();
    Map<String, List<OhlcvCandleView>> getLatestDailyCandlesBatch(int limitPerAsset);
    List<OhlcvCandleView> getOhlcvCandles(String symbol, RadarTimeframe timeframe, int limit);
}

public record CryptoAssetSummaryView(
    String symbol,
    String name,
    boolean isStablecoin,
    int marketCapRank,
    int decimalPlaces
) {}

public record OhlcvCandleView(
    Instant openTime,
    Instant closeTime,
    BigDecimal openUsd,
    BigDecimal highUsd,
    BigDecimal lowUsd,
    BigDecimal closeUsd,
    BigDecimal volumeBase,
    BigDecimal volumeQuoteUsd,
    boolean closed
) {}

public enum RadarTimeframe { M30, H1, H4, D1, W1 }
```

- **Uso em `006`**:
  1. `getMonitoredUniverse()`: invocado às `07:00 BRT` (todos os dias, 24/7) para obter o catálogo ranqueado das Top 250 criptomoedas monitoradas.
  2. `getLatestDailyCandlesBatch(180)`: invocado em lote às `07:00 BRT` mapeando `symbol -> candles diários` para cálculo determinístico (`SMA 20/50`, pivôs, padrões e `Regiões Importantes`).
  3. `getOhlcvCandles(symbol, RadarTimeframe.D1, 150)`: invocado sob demanda por `GET /api/v1/technical-analysis/analyses/{analysisId}/chart` para compor a série diária do gráfico anotado (`FR-013`/`FR-016`).
- **Garantias esperadas**: leitura puramente local (`rd_ohlcv_candle` / TimescaleDB + cache interno do `radar`), zero chamadas HTTP externas síncronas no caminho de `006`, todos os valores numéricos em `BigDecimal`.

---

### 3.2 Consumido de `004-stocks-inteligencia` (`com.cryptostocks.stocks.api`)

Alinhado caractere por caractere a `specs/004-stocks-inteligencia/contracts/modulith-api.md`. Consumido exclusivamente por `com.cryptostocks.technicalanalysis.adapter.out.modulith.StocksUsMarketDataAdapter` (chaveado por `String ticker`, nunca por `UUID`):

```java
package com.cryptostocks.stocks.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface UsStocksMarketDataPort {
    UsStocksUniverseSnapshotDto getTop200BubbleSnapshot();
    List<StockDailyOhlcvDto> getDailyOhlcvHistory(String ticker, LocalDate fromDate, LocalDate toDate);
    Map<String, List<StockDailyOhlcvDto>> getTop200DailyOhlcvBatch(int tradingDays);
    UsMarketSessionStatusDto getUsMarketSessionStatus(Instant atUtc);
}

public record UsMarketSessionStatusDto(
    boolean tradingDay,
    String sessionState,
    String holidayName,
    LocalDate currentOrLastTradingDate,
    LocalDate previousCompletedTradingDate,
    LocalDate nextTradingDate,
    Instant currentSessionOpenUtc,
    Instant currentSessionCloseUtc,
    Instant nextRegularOpenUtc,
    Instant nextRegularCloseUtc
) {}

public record UsStocksUniverseSnapshotDto(
    List<UsStockBubbleItemDto> items,
    UsMarketSessionStatusDto sessionStatus,
    Instant lastRegularCloseAtUtc,
    Instant asOfUtc,
    boolean stale
) {}

public record UsStockBubbleItemDto(
    int marketCapRank,
    String ticker,
    String companyName,
    String sectorCode,
    BigDecimal priceUsd,
    BigDecimal marketCapUsd,
    BigDecimal change1hPct,
    BigDecimal change24hPct,
    BigDecimal change1wPct,
    BigDecimal change1mPct,
    BigDecimal marketCapDelta1hUsd,
    BigDecimal marketCapDelta24hUsd,
    BigDecimal marketCapDelta1wUsd,
    BigDecimal marketCapDelta1mUsd
) {}

public record StockDailyOhlcvDto(
    String ticker,
    LocalDate tradeDate,
    BigDecimal open,
    BigDecimal high,
    BigDecimal low,
    BigDecimal close,
    BigDecimal adjustedClose,
    BigDecimal volume
) {}
```

- **Uso em `006`**:
  1. `getUsMarketSessionStatus(Instant atUtc)`: consultado às `07:00 BRT` (via `Clock` UTC) para pular geração em fins de semana e feriados oficiais NYSE/Nasdaq (`tradingDay == false`), preservando integralmente o último lote válido de dia útil (`FR-002`, `FR-003`).
  2. `getTop200BubbleSnapshot()`: fornece a lista ranqueada Top 200 (`marketCapRank`, `ticker`, `companyName`, `priceUsd`) às `07:00 BRT` em dias úteis norte-americanos.
  3. `getTop200DailyOhlcvBatch(180)`: invocado em lote às `07:00 BRT` para o cálculo determinístico das Top 200 ações (mapeando `ticker -> candles diários`).
  4. `getDailyOhlcvHistory(ticker, fromDate, toDate)`: invocado sob demanda por `GET /api/v1/technical-analysis/analyses/{analysisId}/chart` (ex.: `fromDate = analysisDate.minusDays(230)`, `toDate = analysisDate`, cobrindo ~150 pregões) para montar o gráfico anotado.
- **Evento opcional de prontidão de `004`**: `com.cryptostocks.stocks.api.UsStocksDailyOhlcvClosedEvent(LocalDate tradingDate, int top200SyncedCount, Instant completedAtUtc)` pode ser observado opcionalmente via `@ApplicationModuleListener` para telemetria de disponibilidade dos fechamentos diários, mantendo o scheduler das `07:00 BRT` (com janelas de recuperação `07:30`/`08:00 BRT` e guarda `source_ohlcv_close_date`) como gatilho determinístico principal.
- **Garantias esperadas**: leitura puramente local (`st_stock_ohlcv_daily` / `st_us_market_holiday` de `004`), zero chamadas HTTP externas síncronas no lote das `07:00 BRT`, precisão exclusiva `BigDecimal`.

---

### 3.3 Consumido do Núcleo Compartilhado `shared` (`com.cryptostocks.shared`)

Alinhado caractere por caractere a `specs/007-social-noticias-plataforma/contracts/modulith-api.md` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`):

```java
package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.OwnerId;
import java.util.function.Supplier;

public interface OwnerContextPort {
    OwnerId currentOwner();
    <T> T runAs(OwnerId ownerId, Supplier<T> action);
}

public interface AiAnalysisPort {
    // Método consumido por 006 (via adapter.out.ai.SpringAiCommentaryAdapter):
    TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest request);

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

public interface TextSanitizerPort {
    String toStrictPlainText(String rawInput, int maxLength);
    String sanitizeForLog(String rawValue);
    String sanitizeExternalHttpsUrl(String rawUrl);
    String enforceNonAdvisoryTone(String text);
}
```

| Porta / Componente (`shared`) | Métodos Consumidos em `technicalanalysis` | Regra de Governança |
| --- | --- | --- |
| `com.cryptostocks.shared.port.AiAnalysisPort` | `synthesizeGroundedText(TextSynthesisRequest)` (encapsulado em `adapter.out.ai.SpringAiCommentaryAdapter`) | Sempre invocado **fora** de `@Transactional`; trata `Generated` e `UnavailableFallbackRequired` com fallback automático para `DeterministicCommentaryGenerator` em erro, cota ou violação não-consultiva (`G5`, `G6`, `G8`). |
| `com.cryptostocks.shared.port.OwnerContextPort` | `currentOwner()`, `runAs(OwnerId, Supplier<T>)` (`OwnerId` via `ScopedValue<UUID>`) | Correlação estruturada de logs e Bucket4j per-owner na geração de comentário IA; mantém prontidão total para Fase 2 JWT/OAuth2 sem reescrita (`G3`). |
| `com.cryptostocks.shared.port.TextSanitizerPort` | `toStrictPlainText(String, int)`, `sanitizeForLog(String)`, `enforceNonAdvisoryTone(String)` | OWASP Java HTML Sanitizer `20261110.1` na sanitização de `query`, logs estruturados e validação anti-XSS + camada extra não-consultiva sobre a saída de IA (`G4`, `G8`). |
| `java.time.Clock` (bean UTC em `shared`) | `instant()` convertido explicitamente para `America/Sao_Paulo` (07:00 BRT) e `America/New_York` (pregão EUA) | Proibido `LocalDate.now()` / `Instant.now()` sem `Clock` injetado (`G2`). |

---

## 4. API Pública e Eventos Expostos por `technicalanalysis` (`com.cryptostocks.technicalanalysis.api`)

O pacote `com.cryptostocks.technicalanalysis.api` (anotado com `@NamedInterface("api")`) expõe uma superfície pública mínima e estável para observabilidade, shell unificado ou futuras extensões sem vazar entidades JPA (`ta_*`) nem regras internas de domínio:

```java
package com.cryptostocks.technicalanalysis.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Escopo de mercado do módulo 006 (distinto de com.cryptostocks.shared.domain.MarketType).
 */
public enum TechnicalAnalysisMarket {
    CRYPTO,
    US_STOCKS
}

/**
 * Query port público somente leitura para consulta ao lote PUBLISHED mais recente por mercado.
 */
public interface TechnicalAnalysisBatchSummaryPort {
    Optional<PublishedBatchSummary> findLatestPublishedBatch(TechnicalAnalysisMarket market);
}

/**
 * Projeção imutável do lote publicado mais recente.
 */
public record PublishedBatchSummary(
    UUID batchId,
    TechnicalAnalysisMarket market,
    LocalDate analysisDate,
    LocalDate sourceOhlcvCloseDate,
    int analyzedCount,
    Instant publishedAtUtc
) {}

/**
 * Evento de domínio Spring Modulith emitido via ApplicationEventPublisher na transação
 * atômica de promoção PROCESSING -> PUBLISHED (Transactional Outbox / event_publication).
 */
public record TechnicalAnalysisBatchPublishedEvent(
    UUID batchId,
    TechnicalAnalysisMarket market,
    LocalDate analysisDate,
    int analyzedCount,
    Instant publishedAtUtc
) {}
```

- **Garantia Acíclica (Gate `G1`)**: como `com.cryptostocks.technicalanalysis` declara `allowedDependencies = {"shared", "radar :: api", "stocks :: api"}`, é estritamente proibido que `002 radar` ou `004 stocks` consumam `com.cryptostocks.technicalanalysis.api` (impedindo qualquer ciclo no grafo DAG).

---

## 5. Verificação Arquitetural Automatizada (`ApplicationModules.verify()` + `ArchUnit 1.5.1`)

As regras abaixo são verificadas obrigatoriamente em todo build (`G1`, `G7`):

1. **Fronteira Spring Modulith**: `ApplicationModules.of(CryptoStocksApplication.class).verify()` confirma que `technicalanalysis` declara `@ApplicationModule(displayName = "Technical Analysis", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`, expõe exclusivamente `@NamedInterface("api")` em `com.cryptostocks.technicalanalysis.api`, apresenta zero ciclos e zero importação de `..radar.domain..`, `..radar.application..`, `..radar.adapter..`, `..stocks.domain..`, `..stocks.application..` ou `..stocks.adapter..`.
2. **Pureza Hexagonal do Domínio**: classes em `..technicalanalysis.domain..` não podem importar `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `java.net.http..` nem qualquer subpacote de `..adapter..` ou `..application..`.
3. **Ausência de `double`/`float` no Domínio, API e DTOs**: regra ArchUnit dedicada falha o build se qualquer campo ou assinatura pública em `..technicalanalysis.domain..`, `..technicalanalysis.api..` ou `..technicalanalysis.adapter.in.web..` declarar tipos primitivos/wrappers `double`, `Double`, `float` ou `Float`.
4. **Controllers Enxutos e Zero `@Entity` na API**: `..technicalanalysis.adapter.in.web..` depende apenas de `..application.port.in..` (e tipos públicos `api`/`shared.domain`) e nunca referencia classes anotadas com `@Entity` nem repositórios Spring Data.
5. **Proibição de Chamadas Externas Diretas em `006`**: nenhuma classe em `..technicalanalysis..` pode importar `RestClient`, `HttpClient` ou `WebClient` diretamente (toda comunicação externa de IA ocorre exclusivamente via `com.cryptostocks.shared.port.AiAnalysisPort`).
