# Contrato Inter-Módulos Spring Modulith (`com.cryptostocks.monitor`)

**Feature**: `003-monitor-alertas` | **Spring Modulith**: `2.1.2` | **Java**: `25 LTS`  
**Princípio Aplicável**: Princípio I (Gate G1) & Princípio IV (Gate G5)

---

## 1. Declaração do `ApplicationModule` e Dependências Permitidas

O módulo `com.cryptostocks.monitor` é um módulo fechado (*closed application module*) no monólito modular. Ele **não** acessa nenhuma tabela, entidade JPA, repositório ou pacote interno de outros módulos. Toda comunicação transversal ocorre exclusivamente pelos contratos abaixo:

```java
// backend/src/main/java/com/cryptostocks/monitor/package-info.java
@org.springframework.modulith.ApplicationModule(
    displayName = "Monitor & Alerts",
    allowedDependencies = {"shared", "radar :: api"}
)
package com.cryptostocks.monitor;
```

```java
// backend/src/main/java/com/cryptostocks/monitor/api/package-info.java
@org.springframework.modulith.NamedInterface("api")
package com.cryptostocks.monitor.api;
```

- **Módulo proprietário**: `com.cryptostocks.monitor` (`displayName = "Monitor & Alerts"`)
- **Dependências explicitamente declaradas** (`@ApplicationModule(displayName = "Monitor & Alerts", allowedDependencies = {"shared", "radar :: api"})`):
  1. `com.cryptostocks.shared` (`OPEN` kernel — inclui `OwnerContextPort`, `TextSanitizerPort`, `CurrencyPreferencePort` implementado por `platform` via DIP, e `Clock` UTC)
  2. `com.cryptostocks.radar.api` (interface pública nomeada `@NamedInterface("api")` do módulo `002-radar-cripto`)
- **Módulos proibidos**: `portfolio`, `stocks`, `bubble`, `technicalanalysis`, `platform` (zero dependência direta; moeda preferencial é lida exclusivamente via `com.cryptostocks.shared.port.CurrencyPreferencePort`), além de qualquer subpacote interno (`domain`, `application`, `adapter`, `infrastructure`) de `radar`.

```mermaid
flowchart LR
    subgraph Radar["002 · com.cryptostocks.radar"]
        R_EVT["radar.api.RadarCycleCompletedEvent"]
        R_PORT["radar.api.RadarSnapshotQueryPort"]
    end

    subgraph Shared["shared (OPEN Kernel)"]
        S_OWNER["shared.port.OwnerContextPort"]
        S_SAN["shared.port.TextSanitizerPort"]
        S_CURR["shared.port.CurrencyPreferencePort"]
        S_CLK["java.time.Clock (UTC)"]
    end

    subgraph Monitor["003 · com.cryptostocks.monitor"]
        M_LIS["adapter.in.event.RadarCycleCompletedEventListener\n(@ApplicationModuleListener)"]
        M_ADAPT["adapter.out.radar.RadarSnapshotQueryAdapter"]
        M_APP["application.service.*\n(Casos de Uso @Transactional)"]
        M_DOM["domain.*\n(Java Puro · BigDecimal)"]
        M_WEB["adapter.in.web.*\n(/api/v1/monitor/**)"]
        M_DB["adapter.out.persistence.*\n(mn_* · PG18/TimescaleDB · RLS)"]
    end

    R_EVT -->|"Spring Modulith Outbox\n(event_publication)"| M_LIS
    M_LIS --> M_APP
    M_APP --> M_ADAPT
    M_ADAPT -->|"Chamada em processo\n(0 HTTP externo)"| R_PORT
    M_APP --> S_OWNER
    M_APP --> S_SAN
    M_APP --> S_CURR
    M_APP --> S_CLK
    M_APP --> M_DOM
    M_APP --> M_DB
    M_WEB --> M_APP
```

---

## 2. Eventos de Domínio Consumidos (`adapter/in/event`)

### 2.1 `com.cryptostocks.radar.api.RadarCycleCompletedEvent`

Publicado transacionalmente pelo módulo `002-radar-cripto` ao final de cada ciclo de cálculo de 5 minutos sobre o universo **Top 250 criptomoedas** (gerenciado pelo **Spring Modulith Event Publication Registry** na tabela `event_publication`).

- **Contrato imutável canônico (alinhado 1-a-1 a `specs/002-radar-cripto/contracts/modulith-api.md`)**:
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

  public enum RadarFreshnessStatus { FRESH, STALE, UNAVAILABLE }
  ```
  - `UUID cycleId` — identificador único do ciclo de avaliação (chave de idempotência em `mn_evaluation_cycle_checkpoint`).
  - `Instant asOf` — instante UTC exato de conclusão do cálculo dos indicadores no `radar`.
  - `int assetsProcessed` — quantidade de ativos avaliados no universo (esperado até 250, incluindo stablecoins).
  - `int assetsDegraded` — quantidade de ativos em leitura degradada parcial no ciclo.
  - `boolean stale` — `true` se alguma fonte gratuita atingiu limite temporário e o snapshot manteve a última leitura válida.
  - `RadarFreshnessStatus freshnessStatus` — `FRESH` | `STALE` | `UNAVAILABLE`.
  - `List<String> updatedSymbols` — lista de símbolos atualizados no ciclo concluído.
- **Listener no `monitor`**:
  - Classe: `com.cryptostocks.monitor.adapter.in.event.RadarCycleCompletedEventListener`
  - Anotação: `@ApplicationModuleListener` (executa de forma assíncrona após o `COMMIT` da transação do `radar`, com nova transação isolada no `monitor` e retries automáticos geridos pelo Spring Modulith em caso de falha transitória de banco).
  - Delegação: chama exclusivamente `EvaluateMonitorCycleUseCase.evaluateCycle(event.cycleId(), event.asOf(), event.stale())`.
  - Garantia de idempotência: se `event.cycleId()` já constar em `mn_evaluation_cycle_checkpoint`, o evento é reconhecido e encerrado como *no-op* sem gerar eventos duplicados em `mn_alert_event`.

---

## 3. Portas Públicas Consumidas de Outros Módulos

### 3.1 `com.cryptostocks.radar.api.RadarSnapshotQueryPort` (exposta por `002-radar-cripto`)

Consumida exclusivamente pelo adaptador de saída `com.cryptostocks.monitor.adapter.out.radar.RadarSnapshotQueryAdapter` (implementando a porta interna hexagonal `com.cryptostocks.monitor.application.port.out.RadarSnapshotReadPort`), que traduz os DTOs públicos `RadarAssetSnapshotView` e `RadarInlineChartView` do `radar` para objetos puros de domínio `AssetSnapshotView` do `monitor`.

```java
// Métodos consumidos de com.cryptostocks.radar.api.RadarSnapshotQueryPort (002-radar-cripto)
package com.cryptostocks.radar.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RadarSnapshotQueryPort {
    List<RadarAssetSnapshotView> findAllCurrentSnapshots();
    Optional<RadarAssetSnapshotView> findCurrentSnapshotBySymbol(String symbol);
    List<RadarAssetSnapshotView> findCurrentSnapshotsBySymbols(Collection<String> symbols);
    RadarMacroSummaryView getCurrentMacroSummary();
    Optional<RadarInlineChartView> findInlineChartData(
        String symbol,
        RadarTimeframe timeframe,
        CurrencyCode currency,
        int limit
    );
}

public enum RadarTimeframe { M30, H1, H4, D1, W1 }

public record RadarInlineChartView(
    String symbol,
    String name,
    int marketCapRank,
    RadarTimeframe timeframe,
    CurrencyCode currency,
    int priceDecimalPlaces,
    List<InlineChartCandleView> candles,
    List<InlineChartRsiPointView> rsiSeries,
    RadarFreshnessStatus freshnessStatus,
    boolean stale,
    Instant asOf
) {}

public record InlineChartCandleView(
    Instant openTime,
    BigDecimal open,
    BigDecimal high,
    BigDecimal low,
    BigDecimal close,
    BigDecimal volume
) {}

public record InlineChartRsiPointView(
    Instant time,
    BigDecimal rsi,
    BigDecimal rsiMa
) {}
```

| Operação Consumida | Assinatura Canônica (`com.cryptostocks.radar.api.RadarSnapshotQueryPort`) | Finalidade no `003 monitor` | Chamadas Externas |
| --- | --- | --- | --- |
| `findAllCurrentSnapshots()` | `List<RadarAssetSnapshotView> findAllCurrentSnapshots()` | Retorna todos os snapshots atuais do universo Top 250 calculado pelo `radar` (incluindo stablecoins `USDT`, `USDC`, `PYUSD` com `isStablecoin = true`, `marketCapRank`, `marketCapUsd`, `currentPriceUsd`, tendências/transições `trend1h`/`trend1hTransition`/`trendShortTerm`/`trendMediumTerm`/`trendLongTerm` e `trendShortTransition`/`trendMediumTransition`/`trendLongTransition`, `rsi{1h,4h,1d,1w}` e `rsiMa{1h,4h,1d,1w}`, `rsi{1h,4h,1d,1w}Zone`, `stochFastValue`/`stochFastStatus`/`stochSlowValue`/`stochSlowStatus` diário, `ema12Vs50{1h,4h,1d}` e matriz diária `ema9Vs{12,26,50,100}`/`sma9Vs{12,26,50,100}`, `attentionVolumeTriggered`/`attentionVolumeDirection` 1d, e variações `priceChange1hPct`/`priceChange4hPct`/`perf1d`/`perf1w` — tudo em `BigDecimal`, ou `null` quando histórico insuficiente `—`). Usado no ciclo de 5 min e na reavaliação imediata pós-criação/edição de alerta customizado. | **0** (leitura em processo / Caffeine / DB do `radar`) |
| `findCurrentSnapshotBySymbol(...)` | `Optional<RadarAssetSnapshotView> findCurrentSnapshotBySymbol(String symbol)` | Consulta pontual de um ativo específico para enriquecimento ou validação sob demanda sem varrer todo o lote Top 250. | **0** (leitura em processo / Caffeine / DB do `radar`) |
| `findInlineChartData(...)` | `Optional<RadarInlineChartView> findInlineChartData(String symbol, RadarTimeframe timeframe, CurrencyCode currency, int limit)` | Fornece candles OHLCV (`InlineChartCandleView`), série de `Volume` e série de `RSI(14)` (`InlineChartRsiPointView`) para os tempos gráficos `M30`, `H1`, `H4`, `D1`, `W1` (`30m`, `1h`, `4h`, `1d`, `1w`) já convertidos na moeda configurada (`USD` padrão) para atender `GET /api/v1/monitor/assets/{symbol}/quick-chart` (`FR-016`). | **0** (reuso integral do histórico OHLCV do `radar`/`shared`) |

> **Regra de Precisão Compartilhada**: 100% dos campos numéricos nos records públicos de `RadarSnapshotQueryPort` utilizam `BigDecimal` (zero `double`/`float`) e todos os timestamps utilizam `Instant` em UTC.

### 3.2 Portas Transversais Consumidas de `com.cryptostocks.shared` (`OPEN`)

Todas as assinaturas abaixo estão alinhadas caractere-a-caractere com `specs/007-social-noticias-plataforma/contracts/modulith-api.md`:

```java
// com.cryptostocks.shared.port.OwnerContextPort
public interface OwnerContextPort {
    OwnerId currentOwner();
    <T> T runAs(OwnerId ownerId, Supplier<T> action);
}

// com.cryptostocks.shared.port.CurrencyPreferencePort (implementada por 007 platform via DIP)
public interface CurrencyPreferencePort {
    CurrencyCode currentPreferredCurrency();
    ZoneId currentDisplayZoneId();
    QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType);
    QuotePairResolution resolveQuotePair(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency
    );
}

// com.cryptostocks.shared.port.TextSanitizerPort
public interface TextSanitizerPort {
    String toStrictPlainText(String rawInput, int maxLength);
    String sanitizeForLog(String rawValue);
    String sanitizeExternalHttpsUrl(String rawUrl);
    String enforceNonAdvisoryTone(String text);
}
```

| Porta | Pacote | Métodos Consumidos no `003 monitor` | Responsabilidade no `003 monitor` |
| --- | --- | --- | --- |
| `OwnerContextPort` | `com.cryptostocks.shared.port` | `OwnerId currentOwner()`, `<T> T runAs(OwnerId ownerId, Supplier<T> action)` | Resolve `com.cryptostocks.shared.domain.OwnerId` via Java 25 `ScopedValue` (Fase 1: `OwnerId.DEFAULT_INSTANCE_OWNER` `00000000-0000-0000-0000-000000000001`; Fase 2: `Principal`/JWT) e isola avaliação em background por titular. |
| `CurrencyPreferencePort` | `com.cryptostocks.shared.port` | `CurrencyCode currentPreferredCurrency()`, `ZoneId currentDisplayZoneId()`, `QuotePairResolution resolveQuotePair(AssetSymbol, MarketType[, CurrencyCode])` | Consulta a moeda preferencial configurada pelo titular (`USD` padrão, `BRL`, `EUR`) e resolve pares sem redirecionamento acidental para `BRL` na inspeção rápida de gráfico (`FR-016`, `SC-006`), implementada via DIP por `007 platform` sem dependência direta `monitor -> platform`. |
| `TextSanitizerPort` | `com.cryptostocks.shared.port` | `String toStrictPlainText(String rawInput, int maxLength)`, `String sanitizeForLog(String rawValue)`, `String enforceNonAdvisoryTone(String text)` | Sanitiza `name` (`maxLength = 80`) e `description` (`maxLength = 500`) de alertas customizados com **OWASP Java HTML Sanitizer `20261110.1`**, higieniza logs e valida postura não-consultiva (Gate G4 & G8). |
| `Clock` (UTC) | `java.time.Clock` | `Instant instant()` | Injetado por construtor em todos os serviços de aplicação/domínio para timestamps determinísticos em UTC e testabilidade total. |

---

## 4. API Pública Exposta pelo Módulo `com.cryptostocks.monitor.api`

Na Fase 1, o módulo `monitor` é um consumidor folha (*leaf consumer*) na topologia de eventos e expõe apenas uma superfície pública mínima em `com.cryptostocks.monitor.api` (marcada com `@NamedInterface("api")`) para futura observabilidade ou integração com canais externos de notificação (fora de escopo desta Fase 1, conforme *Assumptions* da `spec.md`):

```java
package com.cryptostocks.monitor.api;

import java.time.Instant;
import java.util.UUID;

public record MonitorAlertTriggeredEvent(
    UUID eventId,
    UUID filterId,
    String filterOrigin,   // PRESET | CUSTOM
    UUID ownerId,          // null quando PRESET
    String assetSymbol,
    Instant triggeredAt
) {}

public interface MonitorSummaryQueryPort {
    MonitorModuleHealth getEvaluationStatus();

    record MonitorModuleHealth(
        UUID lastCycleId,
        Instant lastEvaluatedAt,
        boolean stale,
        long activeAlertsCount
    ) {}
}
```

---

## 5. Invariantes Arquiteturais Verificadas em Build (`ApplicationModules.verify()` + ArchUnit 1.5.1)

Todo build Maven (`./mvnw test`) executa obrigatoriamente os testes em `backend/src/test/java/com/cryptostocks/ArchitectureModularityTest.java` e `MonitorArchitectureTest.java`, falhando o build se qualquer regra abaixo for violada:

1. `ApplicationModules.of(CryptoStocksApplication.class).verify()` aprova ausência de ciclos e garante que `monitor` importe exclusivamente `shared` e as interfaces públicas `api` declaradas (`radar :: api`).
2. `com.cryptostocks.monitor.domain..` possui **zero** dependências de `org.springframework..`, `jakarta.persistence..`, `tools.jackson..`, `..adapter..` ou `..application..`.
3. `com.cryptostocks.monitor..` possui **zero** dependências de clientes HTTP (`org.springframework.web.client..`, `java.net.http..`) — prova estrutural de zero chamadas externas duplicadas (Gate G5).
4. `com.cryptostocks.monitor.adapter.in.web..` não referencia nenhuma classe anotada com `@Entity` (`jakarta.persistence.Entity`) nem repositórios Spring Data (`..adapter.out.persistence..`), aceitando e retornando exclusivamente Java `record` DTOs imutáveis (Gate G4 & G6).
5. **Zero** campos ou assinaturas de domínio/DTO em `com.cryptostocks.monitor..` usam `double`, `float`, `Double` ou `Float` para preços, capitalização, RSI, estocástico ou variações percentuais (Gate G2).
6. **Zero** injeções por campo (`@Autowired` em fields) em todo o módulo `com.cryptostocks.monitor..` (Gate G6).
