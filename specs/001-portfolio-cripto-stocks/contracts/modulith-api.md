# Contrato Inter-Módulos Spring Modulith: `com.cryptostocks.portfolio`

**Feature**: `001-portfolio-cripto-stocks`  
**Módulo**: `com.cryptostocks.portfolio`  
**Declaração `@ApplicationModule`**:
```java
@ApplicationModule(
    displayName = "Portfolio",
    allowedDependencies = {"shared", "radar :: api", "stocks :: api"}
)
```
**Verificação Automatizada**: `ApplicationModules.of(CryptoStocksApplication.class).verify()` + `ArchUnit 1.5.1`

> Em estrita conformidade com o **Princípio I** da Constituição (Gate **G1**), `portfolio` opera como **consumidor estritamente acíclico** no grafo de módulos Spring Modulith (`portfolio -> shared`, `portfolio -> radar :: api`, `portfolio -> stocks :: api`), **sem nenhuma dependência direta em `platform`** e **sem nenhuma dependência reversa** de `shared`, `radar`, `stocks` ou `platform` para `portfolio`. Nenhum módulo acessa tabelas `pf_*`, entidades JPA ou pacotes internos (`domain`, `application`, `adapter`) de `portfolio`, e `portfolio` nunca executa `JOIN`s ou FKs SQL contra tabelas de outros módulos.

---

## 1. Mapa Acíclico de Dependências (DAG — Zero Ciclos)

```mermaid
flowchart LR
    PORTFOLIO["001 portfolio<br/>(Consumidor acíclico)"]
    RADAR["002 radar :: api<br/>(Cotações 60s, OHLCV 1d, Trend, Sentimento Cripto)"]
    STOCKS["004 stocks :: api<br/>(Cotações, Busca, Sessão NYSE/Nasdaq e OHLCV 1d Ações EUA)"]
    SHARED["shared (OPEN)<br/>(OwnerContextPort, FavoritePort, CurrencyPreferencePort,<br/>FxRatePort, AssetDirectoryPort, TextSanitizerPort)"]

    PORTFOLIO -- "CryptoMarketDataPort<br/>RadarSnapshotQueryPort" --> RADAR
    PORTFOLIO -- "StocksQuotePort<br/>UsStocksMarketDataPort" --> STOCKS
    PORTFOLIO -- "OwnerContextPort, FavoritePort, CurrencyPreferencePort,<br/>FxRatePort, AssetDirectoryPort, TextSanitizerPort" --> SHARED
    SHARED -. "FavoriteToggledEvent<br/>PreferencesUpdatedEvent (Outbox)" .-> PORTFOLIO
    RADAR -. "RadarCycleCompletedEvent<br/>RadarMacroUpdatedEvent (Outbox)" .-> PORTFOLIO
    STOCKS -. "UsStocksQuotesRefreshedEvent (Outbox)" .-> PORTFOLIO
```

---

## 2. Fronteira Pública de `portfolio` (`com.cryptostocks.portfolio.api`)

Anotada com `@NamedInterface("api")` (`com.cryptostocks.portfolio.api/package-info.java`). Como `portfolio` depende de `shared`, `radar :: api` e `stocks :: api`, **nenhum desses módulos importa `com.cryptostocks.portfolio.api`** (garantindo grafo estritamente DAG em `ApplicationModules.verify()`):

- **Favoritos Unificados (`001` ↔ `002`)**: Residem em `com.cryptostocks.shared.port.FavoritePort` (`sh_user_favorites`, `V006`, `owner_id` + `FORCE ROW LEVEL SECURITY`) com sincronização via `com.cryptostocks.shared.event.FavoriteToggledEvent`. Os endpoints REST `/api/v1/portfolio/favorites/**` delegam integralmente a `FavoritePort` mapeando `portfolio.domain.model.AssetClass` (`CRYPTO` | `US_STOCK`) ↔ `com.cryptostocks.shared.domain.MarketType` (`CRYPTO` | `US_STOCK`) na borda de adaptador.
- **Aquecimento de Cotações 60s (Sem Dependência Reversa)**: O agendador próprio do módulo (`com.cryptostocks.portfolio.adapter.in.scheduler.PortfolioQuoteCacheWarmer`, executando a cada 60s) lê os símbolos/tickers distintos atualmente detidos ou favoritados pelo titular e invoca diretamente `CryptoMarketDataPort.getCurrentQuotes(symbols)` (`002`) e `StocksQuotePort.getLatestQuotes(tickers)` (`004`), mantendo o cache L1 Caffeine aquecido sem que `shared` ou `stocks` precisem importar `portfolio`.
- **Evento Público de Observabilidade/Auditoria (Opcional, Zero Consumidores em `shared`/`radar`/`stocks`/`platform`)**:
  ```java
  package com.cryptostocks.portfolio.api;

  import com.cryptostocks.shared.domain.MarketType;
  import com.cryptostocks.shared.domain.OwnerId;
  import java.time.Instant;
  import java.util.UUID;

  public record PortfolioOperationRecordedEvent(
      OwnerId ownerId,
      MarketType marketType,
      UUID assetId,
      String assetSymbol,
      String operationType,   // CONTRIBUTION_CREATED | CONTRIBUTION_UPDATED | CONTRIBUTION_DELETED | WITHDRAWAL_CREATED | WITHDRAWAL_DELETED
      Instant occurredAt
  ) {}
  ```

---

## 3. Contratos Públicos Externos CONSUMIDOS por `portfolio`

Todos os contratos abaixo correspondem **exatamente** às interfaces canônicas exportadas pelo núcleo aberto `shared` (`007`) e pelos pacotes `@NamedInterface("api")` de `002 radar` e `004 stocks`. Nenhum alias inexistente é referenciado.

### 3.1 Portas Canônicas do Núcleo Aberto `com.cryptostocks.shared.port`

| Interface Pública Canônica (`shared`) | Métodos Consumidos | Uso no Portfólio (`001`) | Degradação Graciosa |
|---|---|---|---|
| `com.cryptostocks.shared.port.OwnerContextPort` | `OwnerId currentOwner()`, `<T> T runAs(OwnerId, Supplier<T>)` | Resolve `com.cryptostocks.shared.domain.OwnerId` ativo via `ScopedValue` (UUID padrão da instância na Fase 1; JWT `sub` na Fase 2) | Fail-closed (rejeita contexto ausente) |
| `com.cryptostocks.shared.port.FavoritePort` | `listFavorites(MarketType)`, `listFavoriteSymbols(MarketType)`, `isFavorite(MarketType, AssetSymbol)`, `addFavorite(MarketType, AssetSymbol)`, `addFavoriteByAssetId(MarketType, UUID)`, `removeFavorite(MarketType, AssetSymbol)`, `removeFavoriteByAssetId(MarketType, UUID)` | Gestão do painel de Favoritos segregado (`MarketType.CRYPTO` / `MarketType.US_STOCK`) sobre `sh_user_favorites` (`V006` + RLS), sincronizado bidirecionalmente com `002-radar` sem ciclo | Fail-fast transacional com RLS |
| `com.cryptostocks.shared.port.CurrencyPreferencePort` | `currentPreferredCurrency()`, `currentDisplayZoneId()`, `updatePreferredCurrency(CurrencyCode)`, `resolveQuotePair(AssetSymbol, MarketType)` *(implementado por `platform` via DIP)* | Leitura e sincronização da moeda global (`USD` padrão, `BRL`, `EUR`) e fuso de exibição sem dependência direta em `platform` | Fallback seguro para `CurrencyCode.USD` |
| `com.cryptostocks.shared.port.FxRatePort` | `getLatestRate(CurrencyCode, CurrencyCode)`, `getHistoricalRate(CurrencyCode, CurrencyCode, LocalDate)` | Conversão spot `USD`/`BRL`/`EUR` (`sh_fx_rates`) e taxa histórica por `LocalDate` (`sh_fx_rate_history`) para aportes retroativos | *Stale-while-revalidate* com `fxAsOf` e `stale: true` |
| `com.cryptostocks.shared.port.AssetDirectoryPort` | `findById(UUID)`, `findAllByIds(Collection<UUID>)`, `findBySymbolAndMarket(AssetSymbol, MarketType)`, `findByAliasOrSymbol(String)`, `findOrRegisterAsset(MarketType, String, String, String)` | Resolução canônica por `UUID`/símbolo e registro sob demanda no catálogo `sh_assets` (incluindo criptos low-cap rank `2000–3000+`) sem `JOIN`/FK cross-module | Cache Caffeine; bloqueia incompatibilidade de classe (`422`) |
| `com.cryptostocks.shared.port.TextSanitizerPort` | `toStrictPlainText(String, int)`, `sanitizeForLog(String)`, `enforceNonAdvisoryTone(String)` | Sanitização anti-XSS (`OWASP Java HTML Sanitizer 20261110.1`) em nomes de carteiras e anotações de ativo/lote, logs seguros e garantia não-consultiva | Fail-closed (rejeita entrada malformada) |

### 3.2 Portas Públicas Canônicas de `radar :: api` e `stocks :: api`

| Interface Pública Canônica | Módulo Provedor | Métodos Consumidos | Uso no Portfólio (`001`) | Degradação Graciosa |
|---|---|---|---|---|
| `com.cryptostocks.radar.api.CryptoMarketDataPort` | `radar :: api` (`002`) | `getCurrentQuotes(Collection<String>)`, `findQuoteBySymbol(String)`, `getMonitoredUniverse()`, `getOhlcvCandles(String, RadarTimeframe.D1, int)` | Cotações spot cripto no ciclo de 60s, `marketCapRank`, autocomplete cripto e fechamentos diários `D1` para Rentabilidade Histórica | Preserva última cotação válida com `quotesAsOf` e `stale: true` |
| `com.cryptostocks.radar.api.RadarSnapshotQueryPort` | `radar :: api` (`002`) | `findCurrentSnapshotBySymbol(String)`, `findCurrentSnapshotsBySymbols(Collection<String>)`, `getCurrentMacroSummary()` | Indicador informativo de **Tendência** cripto no Panorama Geral e painel de **Sentimento** Cripto (Top 250) | Tendência → `UNAVAILABLE`; Sentimento low-cap (`rank 2000–3000+`) → omitido graciosamente sem erro |
| `com.cryptostocks.stocks.api.StocksQuotePort` | `stocks :: api` (`004`) | `getLatestQuotes(Collection<String>)`, `getOrFetchQuoteOnDemand(String)`, `searchUsStocks(String, int)` | Cotações spot de Ações EUA no ciclo de 60s, busca/autocomplete estritamente filtrado para `US_STOCK` e derivação de tendência diária | Preserva última cotação de fechamento válida com `dataStatus: MARKET_CLOSED` ou `stale: true` |
| `com.cryptostocks.stocks.api.UsStocksMarketDataPort` | `stocks :: api` (`004`) | `getDailyOhlcvHistory(String, LocalDate, LocalDate)`, `getUsMarketSessionStatus(Instant)` | Fechamentos diários OHLCV de Ações EUA para Rentabilidade Histórica (`WEEKLY`/`MONTHLY`/`YEARLY`) e estado do pregão NYSE/Nasdaq (`OPEN`/`CLOSED`) | Usa pontos reais disponíveis desde o 1o aporte sem erro |

---

## 4. Separação Hexagonal Interna: `application.port.out.*` vs. Adaptadores `adapter/out/*`

Para preservar a pureza hexagonal do domínio (`com.cryptostocks.portfolio.domain` não importa Spring, JPA nem módulos externos), o módulo separa explicitamente suas **portas de saída internas** (`application.port.out.*`) das **APIs públicas externas** consumidas pelos adaptadores:

- **Portas de Persistência Internas (`com.cryptostocks.portfolio.application.port.out.*`, implementadas por `adapter/out/persistence/*`)**:
  - `PortfolioWalletRepository` (`pf_wallets`), `PortfolioContributionRepository` (`pf_contributions`), `PortfolioWithdrawalRepository` (`pf_withdrawals`), `PortfolioAssetSettingsRepository` (`pf_asset_settings`), `PortfolioViewPreferencesRepository` (`pf_view_preferences`), `PortfolioProfitabilitySnapshotRepository` (`pf_profitability_snapshots`), `PortfolioIdempotencyRepository` (`pf_idempotency_record`).
- **Gateways Internos de Mercado (`com.cryptostocks.portfolio.application.port.out.*`, implementados por `adapter/out/marketdata/*`)**:
  - `PortfolioMarketQuoteGateway` → delega a `CryptoMarketDataPort` (`radar :: api`) + `StocksQuotePort` (`stocks :: api`) + `UsStocksMarketDataPort.getUsMarketSessionStatus` (`stocks :: api`), traduzindo `AssetClass` ↔ `MarketType`.
  - `PortfolioHistoricalCloseGateway` → delega a `CryptoMarketDataPort.getOhlcvCandles(..., RadarTimeframe.D1, ...)` (`radar :: api`) + `UsStocksMarketDataPort.getDailyOhlcvHistory(...)` (`stocks :: api`).
  - `PortfolioTrendSentimentGateway` → delega a `RadarSnapshotQueryPort` (`radar :: api`) + `StocksQuotePort` (`stocks :: api`).
  - `PortfolioAssetSearchGateway` → delega a `AssetDirectoryPort` (`shared`) + `CryptoMarketDataPort.getMonitoredUniverse()` (`radar :: api`) + `StocksQuotePort.searchUsStocks(...)` (`stocks :: api`).
- **Portas Transversais do Núcleo Aberto (`com.cryptostocks.shared.port.*`)**:
  - Consumidas diretamente na camada `application.service` (com mapeamento explícito `AssetClass` ↔ `MarketType` em `AssetClassMapper`), sem criação de interfaces-espelho redundantes: `OwnerContextPort`, `FavoritePort`, `CurrencyPreferencePort`, `FxRatePort`, `AssetDirectoryPort`, `TextSanitizerPort` e `java.time.Clock`.

---

## 5. Eventos Assíncronos Consumidos por `portfolio` (`adapter/in/event`)

Ouvidos exclusivamente via `@ApplicationModuleListener` (Spring Modulith Transactional Outbox):

| Evento Consumido | Pacote / Origem | Assinatura Canônica (`record`) | Ação em `portfolio` |
|---|---|---|---|
| `FavoriteToggledEvent` | `com.cryptostocks.shared.event` (`shared`) | `(OwnerId ownerId, UUID assetId, MarketType marketType, AssetSymbol symbol, boolean favorited, Instant occurredAt)` | Invalida cache L1 Caffeine `portfolio:favorites` e `portfolio:overview` do `ownerId` afetado |
| `PreferencesUpdatedEvent` | `com.cryptostocks.shared.event` (`shared`) | `(OwnerId ownerId, CurrencyCode previousCurrency, CurrencyCode newCurrency, String lastActiveModule, Instant occurredAt)` | Invalida cache `portfolio:preferences` mantendo filtros de carteira e privacidade intactos |
| `RadarCycleCompletedEvent` | `com.cryptostocks.radar.api` (`002-radar`) | `(UUID cycleId, Instant asOf, int assetsProcessed, int assetsDegraded, boolean stale, RadarFreshnessStatus freshnessStatus, List<String> updatedSymbols)` | Invalida cache de projeção de tendência e sentimento cripto (`portfolio:overview`, `portfolio:sentiment`) |
| `RadarMacroUpdatedEvent` | `com.cryptostocks.radar.api` (`002-radar`) | `(Instant updatedAt, Set<MacroIndicatorKey> refreshedIndicators, Set<MacroIndicatorKey> degradedIndicators)` | Invalida cache `portfolio:sentiment` para refletir sentimento diário BTC atualizado |
| `UsStocksQuotesRefreshedEvent` | `com.cryptostocks.stocks.api` (`004-stocks`) | `(Instant cycleTimestampUtc, int updatedTickersCount, boolean degraded, String primaryProvider)` | Invalida cache L1 Caffeine de cotações/projeções `US_STOCK` (`portfolio:overview`, `portfolio:quotes`) para refletir o ciclo mais recente sem chamadas externas extras |

---

## 6. Regras ArchUnit & Spring Modulith Verificadas em Build

1. `ApplicationModules.of(CryptoStocksApplication.class).verify()` confirma:
   - `portfolio` declara `@ApplicationModule(displayName = "Portfolio", allowedDependencies = {"shared", "radar :: api", "stocks :: api"})` — zero dependência em `platform`, `monitor`, `bubble` ou `technicalanalysis`.
   - Zero ciclos no grafo global de módulos (nenhum módulo acessa `portfolio` de volta).
2. `com.cryptostocks.portfolio.domain..` **NÃO** pode importar `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `com.cryptostocks.portfolio.adapter..` nem qualquer tipo de `radar`/`stocks`/`platform`.
3. `com.cryptostocks.portfolio.adapter.in.web..` depende apenas de `application.port.in..` e DTOs `record` — **PROIBIDO** importar `adapter.out.persistence..` ou classes anotadas com `@Entity`.
4. Proibição ArchUnit (`1.5.1`) de campos ou parâmetros de tipos `double`, `float`, `Double`, `Float` em `com.cryptostocks.portfolio.domain..` e `com.cryptostocks.portfolio.application..`.
5. Proibição ArchUnit de `@Autowired` em campos (*field injection*).
