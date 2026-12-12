# Contrato de API Spring Modulith — Módulo `bubble` (`005-bubble-heatmap`)

**Módulo**: `com.cryptostocks.bubble`  
**Declaração `@ApplicationModule`**:
```java
@ApplicationModule(
    displayName = "Bubble Heatmap",
    allowedDependencies = {"shared", "radar :: api", "stocks :: api"}
)
```
**Pacote Público Exposto**: `com.cryptostocks.bubble.api` (`com.cryptostocks.bubble.api/package-info.java` anotado com `@NamedInterface("api")`)  
**Regra Constitucional (Princípio I & IV — Gates G1 e G5)**:
- `com.cryptostocks.bubble` **NUNCA** acessa tabelas `rd_*`, `st_*` ou `sh_*` via SQL/JPA, nem importa pacotes internos (`domain`, `application`, `adapter`) de outros módulos.
- Toda colaboração com `002 radar` (Top 250 Cripto), `004 stocks` (Top 200 Ações EUA + calendário/sessão NYSE/Nasdaq) e `shared` ocorre **exclusivamente** pelas interfaces públicas abaixo (conectadas às portas de saída hexagonais internas `com.cryptostocks.bubble.application.port.out.*` via adaptadores finos em `adapter/out/*`).
- **Zero Duplicação de Feriados EUA**: A tabela `bb_market_calendar_holiday` (`V053`) armazena **exclusivamente feriados e regras de pregão da B3** (`CHECK (market = 'B3')`). Feriados NYSE/Nasdaq (`st_us_market_holiday`) e status da sessão de ações americanas são consumidos **estritamente** de `004-stocks-inteligencia` via `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`.
- Verificado automaticamente no build via `ApplicationModules.of(CryptoStocksApplication.class).verify()` e testes `ArchUnit 1.5.1`.

---

## 1. Portas e Eventos Consumidos pelo Módulo `bubble`

### 1.1 Consumo de `002 radar` (`radar :: api`) — `com.cryptostocks.radar.api.CryptoMarketDataPort`
**Propósito**: Obter o snapshot ranqueado dos **Top 250 Cripto** já ingeridos por `002 radar` (Binance Public + CoinGecko Demo) sem realizar nenhuma chamada HTTP externa duplicada, com paridade exata de assinatura frente a `specs/002-radar-cripto/contracts/modulith-api.md`.

```java
package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface CryptoMarketDataPort {

    /**
     * Retorna cotações e variações multi-janela (1h, 24h, 7d, 30d) do universo Top 250
     * ordenadas por capitalização de mercado USD decrescente.
     * (Demais métodos da interface canônica — getCurrentQuotes, getMonitoredUniverse,
     * getOhlcvCandles, getLatestDailyCandlesBatch, findQuoteBySymbol — pertencem a outros consumidores.)
     */
    List<CryptoQuoteView> getTop250Quotes();
}

public record CryptoQuoteView(
    String symbol,                  // ex.: "BTC", "ETH", "KAITO"
    String name,                    // ex.: "Bitcoin"
    boolean isStablecoin,           // preservado como sinal heurístico risk-off
    int marketCapRank,              // 1..250
    BigDecimal priceUsd,            // escala preservada (até 8 casas)
    BigDecimal marketCapUsd,        // ex.: 1925000000000.00
    BigDecimal volume24hUsd,
    BigDecimal changePct1h,         // ex.: 1.4250
    BigDecimal changePct24h,        // ex.: -2.1800
    BigDecimal changePct7d,         // mapeado para janela 1W do Bubble
    BigDecimal changePct30d,        // mapeado para janela 1M do Bubble
    int decimalPlaces,
    RadarFreshnessStatus status,    // FRESH | STALE | UNAVAILABLE
    Instant asOf
) {}

public enum RadarFreshnessStatus {
    FRESH, STALE, UNAVAILABLE
}
```

**Contrato de Uso no `bubble`**:
- Chamado pelo adaptador `CryptoRadarModuleAdapter` (`bubble/adapter/out/marketdata`, implementando `CryptoBubbleSourcePort`) durante o ciclo de materialização de 30 minutos (e em aquecimento de inicialização a frio).
- Os campos `mcap_delta_1h`, `mcap_delta_24h`, `mcap_delta_1w` e `mcap_delta_1m` de Cripto são calculados deterministicamente em `BigDecimal` (`MathContext(20, RoundingMode.HALF_EVEN)`) por `BubbleDeltaCalculator` a partir de `marketCapUsd` e `changePct{1h,24h,7d,30d}` (`MCap - MCap / (1 + pct/100)` quando `marketCapUsd > 0` e `pct > -100%`; caso contrário `null` com `marketCapChangeAvailable = false`).
- Se `status != RadarFreshnessStatus.FRESH`, o `bubble` materializa preservando `source_stale = true` e `asOf` original; se a lista vier vazia ou `UNAVAILABLE` na carga inicial, o `bubble` preserva o último `bb_bubble_snapshot` de `CRYPTO` (ou sinaliza `UPSTREAM_UNAVAILABLE` isolado para `CRYPTO` sem afetar `US_STOCKS` nem `B3`).

---

### 1.2 Consumo de `004 stocks` (`stocks :: api`) — `com.cryptostocks.stocks.api.UsStocksMarketDataPort` e `UsStocksQuotesRefreshedEvent`
**Propósito**: Obter (a) o snapshot ranqueado das **Top 200 Ações Americanas** já ingeridas por `004 stocks` (Yahoo batch + Finnhub + SEC EDGAR) sem chamadas HTTP externas duplicadas e (b) o **estado oficial da sessão e calendário de feriados NYSE/Nasdaq** (`st_us_market_holiday`) sem qualquer duplicação em `bb_*`, com paridade exata frente a `specs/004-stocks-inteligencia/contracts/modulith-api.md`.

```java
package com.cryptostocks.stocks.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface UsStocksMarketDataPort {

    /**
     * Retorna o snapshot consolidado das Top 200 ações americanas ordenado por
     * capitalização de mercado USD decrescente para materialização do Bubble (30 min).
     */
    UsStocksUniverseSnapshotDto getTop200BubbleSnapshot();

    /**
     * Fonte única e autoritativa de feriados NYSE/Nasdaq (st_us_market_holiday) e
     * estado oficial da sessão em America/New_York para um instante UTC.
     */
    UsMarketSessionStatusDto getUsMarketSessionStatus(Instant atUtc);
}

public record UsStocksUniverseSnapshotDto(
    List<UsStockBubbleItemDto> items,
    UsMarketSessionStatusDto sessionStatus,
    Instant lastRegularCloseAtUtc,  // último fechamento regular NYSE/Nasdaq em UTC
    Instant asOfUtc,
    boolean stale
) {}

public record UsStockBubbleItemDto(
    int marketCapRank,              // 1..200
    String ticker,                  // ex.: "AAPL", "NVDA", "BRK.B"
    String companyName,             // ex.: "Apple Inc."
    String sectorCode,
    BigDecimal priceUsd,
    BigDecimal marketCapUsd,
    BigDecimal change1hPct,         // variação intradiária 1h no pregão regular atual (null se pré-mercado/fechado)
    BigDecimal change24hPct,        // variação 1d do pregão atual ou último fechamento
    BigDecimal change1wPct,         // variação acumulada 1 semana
    BigDecimal change1mPct,         // variação acumulada 1 mês
    BigDecimal marketCapDelta1hUsd, // nullable -> derivado em BigDecimal ou indisponível
    BigDecimal marketCapDelta24hUsd,// nullable -> derivado em BigDecimal ou indisponível
    BigDecimal marketCapDelta1wUsd, // nullable -> derivado em BigDecimal ou indisponível
    BigDecimal marketCapDelta1mUsd  // nullable -> derivado em BigDecimal ou indisponível
) {}

public record UsMarketSessionStatusDto(
    boolean tradingDay,
    String sessionState,            // OPEN | PRE_MARKET | AFTER_HOURS | CLOSED
    String holidayName,             // nullable (resolvido exclusivamente de st_us_market_holiday em 004)
    LocalDate currentOrLastTradingDate,
    LocalDate previousCompletedTradingDate,
    LocalDate nextTradingDate,
    Instant currentSessionOpenUtc,  // nullable (null em fins de semana / feriados FULL_CLOSE)
    Instant currentSessionCloseUtc, // nullable (null em fins de semana / feriados FULL_CLOSE)
    Instant nextRegularOpenUtc,
    Instant nextRegularCloseUtc
) {}

/**
 * Evento assíncrono opcional publicado por 004 stocks via Spring Modulith Outbox ao fim de cada ciclo.
 */
public record UsStocksQuotesRefreshedEvent(
    Instant cycleTimestampUtc,
    int updatedTickersCount,
    boolean degraded,
    String primaryProvider
) {}
```

**Contrato de Uso no `bubble`**:
- Chamado pelo adaptador `UsStocksModuleAdapter` (`bubble/adapter/out/marketdata`, implementando `UsStocksBubbleSourcePort`) a cada 30 minutos (e 5 minutos após abertura regular NYSE/Nasdaq às `09:35 ET`), além de poder escutar `UsStocksQuotesRefreshedEvent` via `@ApplicationModuleListener` para invalidação de cache L1 (`bubbleSessionsCache`/`bubbleMapCache`) e transição imediata pós-abertura sem exceder a cadência gratuita de 30 min.
- Quando `marketCapDelta{1h,24h,1w,1m}Usd` vier `null`, `BubbleDeltaCalculator` deriva o delta proporcional em `BigDecimal` a partir de `marketCapUsd` e `change*Pct` (ou mantém `null` com `marketCapChangeAvailable = false` caso os insumos estejam ausentes).
- **Fonte Única de Calendário NYSE/Nasdaq (ZERO duplicação em `bb_*`)**: Feriados NYSE/Nasdaq e status da sessão de `US_STOCKS` são consumidos **estritamente** via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` (`st_us_market_holiday` em `004`), nunca a partir de `bb_market_calendar_holiday` (que aceita exclusivamente `market = 'B3'`). O serviço de domínio `MarketSessionEvaluator` recebe o `UsMarketSessionStatusDto` normalizado pelo adaptador (`AFTER_HOURS` → `CLOSED` para o pregão regular) junto a `lastRegularCloseAtUtc` e aplica a guarda obrigatória: fora de `OPEN` ou antes do primeiro tick com `asOfUtc >= currentSessionOpenUtc`, a projeção `1H` retorna `0.0000` (`zeroedBySession = true`).

---

### 1.3 Consumo do Núcleo Compartilhado — `com.cryptostocks.shared` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`)

Assinaturas canônicas verificadas com paridade exata frente a `specs/007-social-noticias-plataforma/contracts/modulith-api.md` (o módulo `bubble` depende apenas de `shared`, sem qualquer dependência direta em `platform` — `CurrencyPreferencePort` é desnecessário pois o Bubble usa moedas nativas invariantes por mercado `USD`/`BRL`):

| Porta / Componente em `com.cryptostocks.shared` | Assinatura Canônica Exata | Uso no Módulo `bubble` |
|---|---|---|
| `com.cryptostocks.shared.port.OwnerContextPort` | `OwnerId currentOwner()`; `<T> T runAs(OwnerId ownerId, Supplier<T> action)` *(sobre `com.cryptostocks.shared.domain.OwnerId` + `ScopedValue<UUID>`)* | Propagação transversal de titularidade para prontidão transparente de JWT/OAuth2 Fase 2 e auditoria, sem alterar domínio nem schema `bb_*`. |
| `com.cryptostocks.shared.port.SafeHttpClientPort` | `HttpResponsePayload get(String sourceKey, URI targetUri, Map<String, String> headers, Duration readTimeout, int maxPayloadBytes)`; `void assertAllowedExternalLink(String candidateUrl)`; `record HttpResponsePayload(int statusCode, byte[] body, Map<String, String> responseHeaders, String etag, String lastModified)` | Obrigatório em `BrapiListClientAdapter`, `B3GetPortfolioDayAdapter` e `YahooSaBatchAdapter`. Enforça protocolo `https`, allowlist estrita de domínios (`brapi.dev`, `sistemaswebb3-listados.b3.com.br`, `query1.finance.yahoo.com`, `fc.yahoo.com`), proteção contra DNS rebinding/IPs privados, `Redirect.NEVER` e timeouts `5s/10s`. |
| `com.cryptostocks.shared.port.TextSanitizerPort` | `String toStrictPlainText(String rawInput, int maxLength)`; `String sanitizeForLog(String rawValue)`; `String sanitizeExternalHttpsUrl(String rawUrl)`; `String enforceNonAdvisoryTone(String text)` | Sanitiza nomes de empresas, setores, `logo_url` (`https://`) e metadados textuais ingeridos de `brapi.dev`, B3 e Yahoo `.SA` via OWASP Java HTML Sanitizer `20261110.1` antes da persistência em `bb_b3_instrument` e `bb_bubble_snapshot`, além de higienizar `failure_code` e logs contra Log Injection. |
| `java.time.Clock` (UTC Bean em `shared`) | `Clock.systemUTC()` em produção / `Clock.fixed(...)` em testes | Injetado em `MarketSessionEvaluator` e nos serviços de aplicação para avaliação temporal determinística e testável sem depender do fuso da JVM. |
| `GlobalProblemDetailHandler` (`shared`) | `@RestControllerAdvice` → RFC 9457 `application/problem+json` | Traduz exceções de domínio (`BubbleMarketUnavailableException`, `BubbleAssetNotFoundException`, validação `@Valid`) no envelope canônico `ProblemDetail` (9 propriedades + `additionalProperties: true`) sem vazamento de stack trace. |

---

## 2. Porta Pública Exposta pelo Módulo `bubble` (Somente Leitura)

### 2.1 `com.cryptostocks.bubble.api.MarketSessionStatusPort` (`@NamedInterface("api")`)
**Propósito**: Expor o estado oficial independente de sessão (`CONTINUOUS_24_7`, `OPEN`, `PRE_MARKET`, `CLOSED`), calendário de feriados e `referenceCloseAt` de `CRYPTO`, `US_STOCKS` (delegado estritamente a `004 stocks` via `UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)`) e `B3` (avaliado sobre `bb_market_calendar_holiday` restrito a `market = 'B3'`) para módulos estritamente *downstream* que **não** figurem entre as dependências de `bubble` (ex.: `007 platform` para badges de status de pregão B3/global ou futuros consumidores de calendário B3).
**Garantia Acíclica (Gate G1)**: Como `com.cryptostocks.bubble` declara `@ApplicationModule(displayName = "Bubble Heatmap", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})`, **é estritamente proibido** que `002 radar` ou `004 stocks` consumam `com.cryptostocks.bubble.api` (evitando ciclos `bubble <-> stocks` ou `bubble <-> radar` bloqueados por `ApplicationModules.verify()`). O módulo `004 stocks` permanece o único proprietário do calendário NYSE/Nasdaq (`st_us_market_holiday`), enquanto `005 bubble` é o único proprietário do calendário B3 (`bb_market_calendar_holiday`).

```java
package com.cryptostocks.bubble.api;

import java.time.Instant;
import java.util.List;

public interface MarketSessionStatusPort {

    MarketSessionView getSessionStatus(BubbleMarketCode market);

    List<MarketSessionView> getAllSessionStatuses();

    enum BubbleMarketCode {
        CRYPTO, US_STOCKS, B3
    }

    enum SessionLifecycleState {
        CONTINUOUS_24_7, OPEN, PRE_MARKET, CLOSED
    }

    record MarketSessionView(
        BubbleMarketCode market,
        String exchangeName,
        String timezoneId,
        SessionLifecycleState status,
        boolean oneHourZeroed,
        String holidayNamePt,
        Instant regularSessionOpenAt,
        Instant regularSessionCloseAt,
        Instant referenceCloseAt,
        Instant evaluatedAt
    ) {}
}
```

---

## 3. Contratos de Navegação Cruzada no Frontend (Atalho em 1 Clique — `FR-009`)

O painel de inspeção de bolha (`BubbleDetailDrawer`) integra-se aos demais módulos frontend sem acoplamento interno, usando o objeto `deepLink` retornado por `GET /api/v1/bubble/assets/{market}/{symbol}`:

| Mercado | `deepLink.targetModule` | Ação em 1 Clique na UI | Destino / Endpoint Consumido | Preservação de Filtros do Bubble |
|---|---|---|---|---|
| `CRYPTO` | `RADAR_INLINE_CHART` | Abre o componente compartilhado `QuickChartModal` (TradingView Lightweight Charts 5.3) | `GET /api/v1/radar/assets/{symbol}/inline-chart` (`002 radar`) | Total: modal sobrepõe a tela sem desmontar o mapa nem alterar filtros |
| `US_STOCKS` | `STOCKS_DETAIL` | Navega via React Router 8.5 para `/stocks/ticker/{symbol}` | `GET /api/v1/stocks/tickers/{symbol}` (`004 stocks`) | Total via query string / location state (`/bubble?market=US_STOCKS&...`) no retorno |
| `B3` | `NONE` | Exibe todos os indicadores essenciais integralmente no próprio painel de inspeção | `GET /api/v1/bubble/assets/B3/{symbol}` (`005 bubble`) | Total ao fechar o painel |

---

## 4. Verificação Arquitetural Automatizada (`ApplicationModules` + `ArchUnit`)

Regras obrigatórias na suíte `BubbleArchitectureTest` / `ArchitectureModularityTest`:
1. `ApplicationModules.of(CryptoStocksApplication.class).verify()` passa sem ciclos nem acessos a pacotes internos de `radar`, `stocks`, `portfolio`, `monitor`, `technicalanalysis` ou `platform`.
2. Classes em `com.cryptostocks.bubble.domain..` **NÃO** podem importar `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `java.net.http..` nem usar tipos primitivos/wrappers `double`, `float`, `Double`, `Float` em campos, parâmetros ou retornos.
3. Classes em `com.cryptostocks.bubble.adapter.in.web..` **NÃO** podem depender de `adapter.out..` nem retornar classes anotadas com `@Entity`.
4. Toda classe em `com.cryptostocks.bubble.adapter.out.marketdata..` que realize I/O HTTP deve injetar `SafeHttpClientPort` (proibido instanciar `HttpClient.newHttpClient()` ou `RestTemplate` diretamente).
