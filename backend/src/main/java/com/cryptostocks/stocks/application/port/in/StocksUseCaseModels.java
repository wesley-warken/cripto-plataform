package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import com.cryptostocks.stocks.domain.model.StocksEnums.MacroIndexCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Shared read-model records used across Stocks inbound use cases (zero JPA entities, zero double/float).
 */
public final class StocksUseCaseModels {

    private StocksUseCaseModels() {
    }

    public record FreshnessView(
        String subviewKey,
        CadenceTier cadenceTier,
        FreshnessStatus status,
        boolean stale,
        Instant lastValidAsOfUtc,
        String activeProvider,
        String displayTimezone,
        String userNoticePtBr
    ) {
    }

    public record MacroIndexView(
        MacroIndexCode indexCode,
        String displayName,
        BigDecimal currentValue,
        BigDecimal dailyChangePct,
        String unitCurrency,
        MarketSessionState marketStatus,
        Instant referenceAsOfUtc
    ) {
    }

    public record MarketStockRowView(
        String ticker,
        String companyName,
        SectorCode sectorCode,
        String sectorNamePt,
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        BigDecimal marketCapUsd,
        BigDecimal change12mPct,
        BigDecimal peRatio,
        BigDecimal roePct,
        BigDecimal oscillation1yPct,
        BigDecimal rsi14,
        BigDecimal distanceFromHighPct,
        Integer daysToNextEarnings,
        MarketSessionState marketStatus
    ) {
    }

    public record OhlcvPointView(
        LocalDate tradeDate,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        BigDecimal adjustedClose,
        BigDecimal volume
    ) {
    }

    public record StockNewsView(
        UUID id,
        String title,
        String summary,
        String sourceName,
        String externalUrl,
        Instant publishedAtUtc,
        List<String> relatedTickers
    ) {
    }

    public record InsiderTradeView(
        UUID id,
        String ticker,
        String companyName,
        String insiderName,
        String executiveRole,
        String transactionType,
        BigDecimal sharesQuantity,
        BigDecimal pricePerShareUsd,
        BigDecimal totalValueUsd,
        LocalDate transactionDate,
        LocalDate filingDate
    ) {
    }

    public record InstitutionalFundSummaryView(
        UUID id,
        String fundName,
        String managerName,
        String reportQuarter,
        LocalDate quarterEndDate,
        LocalDate filingDate,
        BigDecimal quarterlyReturnPct,
        BigDecimal totalEquityValueUsd,
        int totalPositionsCount,
        int newEntriesCount,
        int increasedCount,
        int reducedOrExitedCount,
        String lagDisclosureNotice
    ) {
    }

    public record DividendItemView(
        UUID id,
        String ticker,
        String companyName,
        LocalDate exDividendDate,
        LocalDate recordDate,
        LocalDate paymentDate,
        BigDecimal amountPerShareUsd,
        BigDecimal annualizedYieldPct,
        String frequency
    ) {
    }

    public record EconomicEventView(
        UUID id,
        String eventName,
        String category,
        LocalDate eventDate,
        Instant scheduledAtUtc,
        String displayTimezone,
        int importanceLevel,
        String status,
        String actualDisplay,
        String forecastDisplay,
        String previousDisplay
    ) {
    }

    public record EarningsEventView(
        UUID id,
        String ticker,
        String companyName,
        String fiscalQuarter,
        LocalDate reportDate,
        Instant scheduledAtUtc,
        String displayTimezone,
        String releaseSession,
        String status,
        BigDecimal epsEstimate,
        BigDecimal epsActual,
        BigDecimal epsSurprisePct,
        BigDecimal revenueEstimateUsd,
        BigDecimal revenueActualUsd,
        BigDecimal revenueSurprisePct,
        BigDecimal priceReactionPct,
        String reactionReferenceType
    ) {
    }

    public record SectorTileView(
        SectorCode sectorCode,
        String sectorNamePt,
        SectorPeriod period,
        BigDecimal returnPct,
        int monitoredStockCount,
        boolean smallSampleWarning,
        String leaderTicker,
        String laggardTicker
    ) {
    }
}
