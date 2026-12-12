# Contrato de API Interna Spring Modulith (`004-stocks-inteligencia`)

**Módulo**: `com.cryptostocks.stocks`  
**Declaração `@ApplicationModule`** (`com.cryptostocks.stocks/package-info.java`):
```java
@ApplicationModule(
    displayName = "Stocks Intelligence",
    allowedDependencies = {"shared"}
)
package com.cryptostocks.stocks;
```
**Pacote Público Exposto** (`com.cryptostocks.stocks.api/package-info.java`):
```java
@NamedInterface("api")
package com.cryptostocks.stocks.api;
```
*(Único pacote acessível por outros `ApplicationModule`s via `allowedDependencies = {..., "stocks :: api"}` em `001 portfolio`, `005 bubble` e `006 technicalanalysis`.)*  
**Verificação Automatizada**: `ApplicationModules.of(CryptoStocksApplication.class).verify()` + regras `ArchUnit 1.5.1` de pureza hexagonal.

> **Regra Constitucional (Princípios I e IV)**: Nenhum módulo consumidor (`portfolio`, `bubble`, `technicalanalysis`, `platform`, `radar`, `monitor`) pode importar pacotes internos (`domain`, `application`, `adapter`), entidades JPA (`st_*`) ou realizar `JOIN`s SQL contra tabelas do módulo `stocks`. Toda colaboração inter-módulos ocorre exclusivamente pelos contratos tipados abaixo, eliminando chamadas HTTP externas duplicadas para o mercado de ações dos EUA.

---

## 0. Fronteiras de Propriedade Única (`004` vs. `005`/`006` e `004` vs. `007`)

1. **Fronteira de Notícias (`st_stock_news` em `004` vs. `pl_news_item` em `007`)**:
   - `st_stock_news` (`004-stocks-inteligencia`) detém **propriedade exclusiva** sobre notícias corporativas e fatos relevantes vinculados a tickers de ações americanas, ingeridos exclusivamente via **Finnhub `/company-news`** e **SEC EDGAR `8-K`**.
   - `004 stocks` **NUNCA** realiza polling dos feeds RSS/Atom macro/cripto nem de `Finnhub /news?category=general,crypto`, que pertencem exclusivamente a `007-social-noticias-plataforma` (`pl_news_item`) — garantindo **zero coleta RSS duplicada** na plataforma.
2. **Fonte Única da Verdade de Feriados NYSE/Nasdaq (`st_us_market_holiday` em `004` vs. `005`/`006`)**:
   - `st_us_market_holiday` (`004`, criada em `V042__stocks_macro_sectors_and_holidays.sql`) é a **única Fonte da Verdade (*Single Source of Truth*)** da plataforma para feriados oficiais e sessões de fechamento antecipado (`13:00 ET`) da NYSE e Nasdaq.
   - Os módulos `005 bubble` (cujo `bb_market_calendar_holiday` armazena estritamente feriados da B3) e `006 technicalanalysis` consomem feriados e estado de pregão dos EUA **exclusivamente** através de `com.cryptostocks.stocks.api.UsStocksMarketDataPort.getUsMarketSessionStatus(Instant)` — **zero duplicação** de feriados EUA fora de `004`.

---

## 1. APIs Públicas Expostas por `com.cryptostocks.stocks.api`

### 1.1 `StocksQuotePort` (Consumido principalmente por `001-portfolio-cripto-stocks`)

Permite ao módulo `portfolio` avaliar carteiras de ações americanas no ciclo de 60 segundos e buscar tickers dos EUA no formulário de aporte sem realizar chamadas externas duplicadas.

```java
package com.cryptostocks.stocks.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface StocksQuotePort {

    /**
     * Retorna a cotação mais recente em cache/banco para um conjunto de tickers EUA.
     * Tickers do Top 200 são servidos diretamente do snapshot local; tickers adicionais
     * mantidos em carteira pelo usuário entram no pool consolidado de atualização gratuita.
     */
    Map<String, StockSpotQuoteDto> getLatestQuotes(Collection<String> tickers);

    /**
     * Consulta cotação de um ticker específico, executando lookup sob demanda (protegido
     * por Resilience4j e cache) caso o ativo ainda não conste em st_stock_instrument.
     */
    Optional<StockSpotQuoteDto> getOrFetchQuoteOnDemand(String ticker);

    /**
     * Busca rápida por ticker ou nome de empresa americana para autocompletar no Portfólio.
     */
    List<StockSearchResultDto> searchUsStocks(String query, int limit);
}
```

#### DTOs Públicos Imutáveis (`record`)
- `StockSpotQuoteDto(String ticker, String companyName, String sectorCode, BigDecimal priceUsd, BigDecimal dailyChangePct, BigDecimal marketCapUsd, String marketStatus, Instant asOfUtc, boolean stale)`
- `StockSearchResultDto(String ticker, String companyName, String exchange, String sectorNamePt, boolean top200, BigDecimal lastPriceUsd)`

---

### 1.2 `UsStocksMarketDataPort` (Consumido por `001-portfolio-cripto-stocks`, `005-bubble-heatmap` e `006-analise-tecnica-auto`)

Fornece ao `bubble` o snapshot completo das Top 200 ações americanas (para o mapa de bolhas de 30 min), ao `portfolio` e ao `technicalanalysis` o histórico diário OHLCV (para rentabilidade histórica de `001` e lote determinístico das 07:00 BRT em dias úteis de `006`) e a `005`/`006` o calendário oficial de pregão e feriados NYSE/Nasdaq a partir da **Fonte Única da Verdade** `st_us_market_holiday` — garantindo **zero chamadas externas redundantes** e **zero duplicação de feriados EUA**.

```java
package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface UsStocksMarketDataPort {

    /**
     * Retorna o snapshot das Top 200 ações americanas para renderização do Bubble (005)
     * e catálogo ranqueado Top 200 da Análise Técnica (006), incluindo variações
     * 1h/24h/1w/1m, market cap, setor e status da sessão NYSE/Nasdaq.
     */
    UsStocksUniverseSnapshotDto getTop200BubbleSnapshot();

    /**
     * Retorna candles diários OHLCV ordenados cronologicamente para um ticker específico
     * a partir de st_stock_ohlcv_daily (usado por 001 Portfolio e 006 Análise Técnica).
     */
    List<StockDailyOhlcvDto> getDailyOhlcvHistory(String ticker, LocalDate fromDate, LocalDate toDate);

    /**
     * Retorna lote consolidado dos últimos N pregões diários para todas as Top 200 ações
     * americanas (usado pelo lote diário das 07:00 BRT de 006 sem rajadas externas).
     */
    Map<String, List<StockDailyOhlcvDto>> getTop200DailyOhlcvBatch(int tradingDays);

    /**
     * Fonte Única da Verdade (America/New_York + tabela st_us_market_holiday em V042):
     * avalia deterministicamente se o instante informado pertence a um dia útil de pregão
     * NYSE/Nasdaq, eventual feriado oficial e o estado atual da sessão (consumido por 005 e 006).
     */
    UsMarketSessionStatusDto getUsMarketSessionStatus(Instant atUtc);
}
```

#### DTOs Públicos Imutáveis (`record`)
- `UsStocksUniverseSnapshotDto(List<UsStockBubbleItemDto> items, UsMarketSessionStatusDto sessionStatus, Instant lastRegularCloseAtUtc, Instant asOfUtc, boolean stale)`
- `UsStockBubbleItemDto(int marketCapRank, String ticker, String companyName, String sectorCode, BigDecimal priceUsd, BigDecimal marketCapUsd, BigDecimal change1hPct, BigDecimal change24hPct, BigDecimal change1wPct, BigDecimal change1mPct, BigDecimal marketCapDelta1hUsd, BigDecimal marketCapDelta24hUsd, BigDecimal marketCapDelta1wUsd, BigDecimal marketCapDelta1mUsd)`
  - Os campos `marketCapDelta1hUsd`, `marketCapDelta24hUsd`, `marketCapDelta1wUsd` e `marketCapDelta1mUsd` são anuláveis (`null` quando sem histórico suficiente ou mercado fechado) e calculados exclusivamente em `BigDecimal`.
- `StockDailyOhlcvDto(String ticker, LocalDate tradeDate, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal close, BigDecimal adjustedClose, BigDecimal volume)`
- `UsMarketSessionStatusDto(boolean tradingDay, String sessionState, String holidayName, LocalDate currentOrLastTradingDate, LocalDate previousCompletedTradingDate, LocalDate nextTradingDate, Instant currentSessionOpenUtc, Instant currentSessionCloseUtc, Instant nextRegularOpenUtc, Instant nextRegularCloseUtc)`
  - `sessionState` assume exclusivamente: `OPEN`, `PRE_MARKET`, `AFTER_HOURS`, `CLOSED`.
  - `currentSessionOpenUtc` e `currentSessionCloseUtc` são anuláveis (`null` em fins de semana e feriados `FULL_CLOSE`, preenchidos com abertura/fechamento regular UTC do pregão corrente quando `tradingDay == true`, suportando a guarda `awaitingOpeningData` em `005 bubble`).
  - `holidayName` é anulável (`null` em dias regulares/fins de semana; preenchido a partir de `st_us_market_holiday` em feriados oficiais da NYSE/Nasdaq), e `previousCompletedTradingDate` é resolvido deterministicamente por `UsMarketCalendar`.

---

## 2. Eventos de Domínio Públicos (Spring Modulith Event Publication Registry)

Publicados via `ApplicationEventPublisher` dentro da transação da camada `application` e persistidos na tabela `event_publication` (*Transactional Outbox*):

| Evento (`com.cryptostocks.stocks.api`) | Payload (`record`) | Quando é Publicado | Consumidores Previstos |
|---|---|---|---|
| `UsStocksQuotesRefreshedEvent` | `(Instant cycleTimestampUtc, int updatedTickersCount, boolean degraded, String primaryProvider)` | Ao final de cada ciclo de atualização de 15 min das Top 200 cotações | `portfolio` (`001`, invalidação de projeção de cotações EUA), `bubble` (`005`, sincronismo de projeção 30m), observabilidade interna |
| `UsStocksDailyOhlcvClosedEvent` | `(LocalDate tradingDate, int top200SyncedCount, Instant completedAtUtc)` | Ao concluir a sincronização noturna de fechamentos diários `st_stock_ohlcv_daily` | `technicalanalysis` (`006`, confirmação de insumos frescos para o lote de 07:00 BRT em dias úteis) |
| `UsStocksDailyReportPublishedEvent` | `(UUID reportId, LocalDate tradingDate, String editionType, String generationSource, Instant generatedAtUtc)` | Após publicação de `PRE_MARKET` ou `MARKET_CLOSE` em dia útil | Auditoria/métricas futuras sem acoplamento direto |

---

## 3. Contratos Consumidos por `com.cryptostocks.stocks` (de `com.cryptostocks.shared`)

O módulo `stocks` consome **exclusivamente** abstrações do núcleo aberto `shared` (`@ApplicationModule(type = ApplicationModule.Type.OPEN)`), com paridade exata às assinaturas canônicas definidas em `specs/007-social-noticias-plataforma/contracts/modulith-api.md`, nunca importando nenhum dos outros 6 módulos de domínio:

| Porta Consumida (`com.cryptostocks.shared.port`) | Métodos Canônicos Consumidos | Finalidade em `stocks` | Garantia de Conformidade |
|---|---|---|---|
| `OwnerContextPort` | `OwnerId currentOwner()`, `<T> T runAs(OwnerId, Supplier<T>)` | Propagação de contexto de titularidade em requisições HTTP e jobs (prontidão para Fase 2 JWT/OAuth2) | Sem alterações de domínio nem schema na evolução para autenticação |
| `FxRatePort` | `FxRateSnapshot getLatestRate(CurrencyCode base, CurrencyCode quote)`, `Optional<FxRateSnapshot> getHistoricalRate(CurrencyCode, CurrencyCode, LocalDate)` | Obtenção da cotação spot e variação diária de `USD/BRL` (`Dólar`) exibida na faixa macro de `Overview` | Zero chamada duplicada à AwesomeAPI/Frankfurter; *stale-while-revalidate* |
| `SafeHttpClientPort` | `HttpResponsePayload get(String sourceKey, URI targetUri, Map<String, String> headers, Duration readTimeout, int maxPayloadBytes)`, `void assertAllowedExternalLink(String candidateUrl)` | Cliente HTTP Spring `RestClient` com validação anti-SSRF (allowlist de domínios, bloqueio de IPs privados/DNS rebinding, `Redirect.NEVER`, Resilience4j e teto de payload) | Obrigatório em todos os adaptadores `adapter/out/marketdata/*` |
| `TextSanitizerPort` | `String toStrictPlainText(String, int)`, `String sanitizeForLog(String)`, `String sanitizeExternalHttpsUrl(String)`, `String enforceNonAdvisoryTone(String)` | Sanitização OWASP HTML (`20261110.1`), validação `https://`, anti-Log Injection e validação de postura não-consultiva em notícias corporativas, SEC/Nasdaq e termos de busca | Prevenção estrutural contra XSS, Log Injection e violações G8 |
| `AiAnalysisPort` | `TextSynthesisResult synthesizeGroundedText(TextSynthesisRequest)` (`Generated` \| `UnavailableFallbackRequired`) | Síntese textual em PT-BR para `Detalhe da Ação` (blocos qualitativos), explicação de `Aceleração` e `Relatórios` (`Pré-Mercado`/`Fechamento`) via Spring AI `2.0.2` (`Gemini Free` / `Ollama Local`) | Executada sempre fora de `@Transactional`; fallback determinístico local em `stocks/domain` caso indisponível ou bloqueada pelo guardrail |
| `Clock` (bean UTC em `shared`) | `Instant instant()`, `ZoneId getZone()` | Fonte única de tempo UTC para cálculos de pregão NYSE/Nasdaq, expiração de cache e reações pós-balanço | 100% determinístico em testes (`Clock.fixed`) |

---

## 4. Matriz de Fronteiras Arquiteturais (Regras `ArchUnit` + `Spring Modulith`)

| Regra Verificada no Build | Origem | Destino Permitido | Destino Proibido |
|---|---|---|---|
| Pureza Hexagonal (`domain`) | `stocks.domain..` | Exclusivamente `java.*` (`BigDecimal`, `Instant`, `LocalDate`, `ZoneId`, coleções padrão) | `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `org.ta4j..`, `stocks.adapter..`, `stocks.application..` |
| Fronteira de Entrada (`web`) | `stocks.adapter.in.web..` | `stocks.application.port.in..`, `stocks.api..`, `shared.domain..` | `stocks.adapter.out..`, repositórios Spring Data, entidades JPA |
| Isolamento Inter-Módulos | Outros módulos (`portfolio`, `bubble`, `technicalanalysis`, etc.) | **Exclusivamente** `stocks.api..` | `stocks.domain..`, `stocks.application..`, `stocks.adapter..` |
| Zero Dependência Circular | `stocks..` | `shared..` | Qualquer import de `portfolio`, `radar`, `monitor`, `bubble`, `technicalanalysis`, `platform` |
