package com.cryptostocks.stocks.application.port.out;

import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Outbound market data gateway port exposing failover-protected external fetches for 004 Stocks.
 */
public interface StocksExternalMarketGatewayPort {

    FailoverResult<List<ExternalQuoteRecord>> fetchBatchQuotes(List<String> tickers);

    Optional<ExternalQuoteRecord> fetchOnDemandQuote(String ticker);

    List<StockOhlcvBar> fetchDailyOhlcv5Y(String ticker);

    FailoverResult<List<ExternalEconomicEventRecord>> fetchEconomicCalendar(LocalDate date);

    FailoverResult<List<ExternalCorporateNewsRecord>> fetchCorporateNews(String ticker, LocalDate fromDate, LocalDate toDate);

    record FailoverResult<T>(
        T payload,
        String activeProvider,
        FreshnessStatus status,
        String userNoticePtBr
    ) {
        public boolean degradedOrStale() {
            return status != FreshnessStatus.FRESH;
        }
    }

    record ExternalQuoteRecord(
        String ticker,
        String companyName,
        String exchange,
        BigDecimal priceUsd,
        BigDecimal previousCloseUsd,
        BigDecimal dailyChangePct,
        BigDecimal dailyVolume,
        BigDecimal avgVolume30d,
        BigDecimal marketCapUsd,
        BigDecimal high52wUsd,
        BigDecimal low52wUsd,
        BigDecimal peRatio,
        BigDecimal dividendYieldPct,
        Instant quoteAsOf
    ) {
    }

    record ExternalEconomicEventRecord(
        String eventKey,
        String eventName,
        String category,
        LocalDate eventDate,
        Instant scheduledAtUtc,
        short importanceLevel,
        boolean released,
        String actualDisplay,
        String forecastDisplay,
        String previousDisplay,
        String sourceName
    ) {
    }

    record ExternalCorporateNewsRecord(
        String title,
        String summary,
        String sourceName,
        String externalUrl,
        Instant publishedAt,
        List<String> relatedTickers
    ) {
    }
}
