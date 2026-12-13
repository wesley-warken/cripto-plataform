package com.cryptostocks.stocks.adapter.out.marketdata;

import com.cryptostocks.stocks.application.port.out.StocksExternalMarketGatewayPort;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StocksEnums.FreshnessStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Automated failover gateway orchestrating Yahoo/Nasdaq 403/429 -> Finnhub/FRED/SEC -> Stale-While-Revalidate.
 * Guarantees zero HTTP 500 propagation on public provider blocks or rate limits (Research Section 6).
 */
@Component
public class FailoverStocksMarketGateway implements StocksExternalMarketGatewayPort {

    private final YahooFinanceBatchAdapter yahooAdapter;
    private final FinnhubStocksAdapter finnhubAdapter;
    private final NasdaqCalendarAdapter nasdaqAdapter;
    private final FredMacroAdapter fredAdapter;

    public FailoverStocksMarketGateway(
        YahooFinanceBatchAdapter yahooAdapter,
        FinnhubStocksAdapter finnhubAdapter,
        NasdaqCalendarAdapter nasdaqAdapter,
        FredMacroAdapter fredAdapter
    ) {
        this.yahooAdapter = yahooAdapter;
        this.finnhubAdapter = finnhubAdapter;
        this.nasdaqAdapter = nasdaqAdapter;
        this.fredAdapter = fredAdapter;
    }

    @Override
    public FailoverResult<List<ExternalQuoteRecord>> fetchBatchQuotes(List<String> tickers) {
        try {
            List<ExternalQuoteRecord> yahooQuotes = yahooAdapter.fetchBatchQuotes(tickers);
            if (!yahooQuotes.isEmpty()) {
                return new FailoverResult<>(yahooQuotes, "YAHOO_BATCH", FreshnessStatus.FRESH, null);
            }
        } catch (RuntimeException ignored) {
            // Fall through cleanly to Finnhub prioritized failover
        }

        if (finnhubAdapter.isConfigured() && tickers != null) {
            List<ExternalQuoteRecord> fallbackQuotes = new ArrayList<>();
            int limit = Math.min(tickers.size(), 50); // Respect Finnhub 60 req/min budget
            for (int i = 0; i < limit; i++) {
                try {
                    finnhubAdapter.fetchQuote(tickers.get(i)).ifPresent(fallbackQuotes::add);
                } catch (RuntimeException ex) {
                    break;
                }
            }
            if (!fallbackQuotes.isEmpty()) {
                return new FailoverResult<>(
                    List.copyOf(fallbackQuotes),
                    "FINNHUB_FALLBACK",
                    FreshnessStatus.STALE,
                    "Fonte primária de cotações indisponível; operando em contingência via Finnhub com cobertura priorizada."
                );
            }
        }

        return new FailoverResult<>(
            List.of(),
            "STALE_CACHE",
            FreshnessStatus.DEGRADED,
            "Fontes públicas de cotações temporariamente indisponíveis; exibindo última leitura válida em cache."
        );
    }

    @Override
    public Optional<ExternalQuoteRecord> fetchOnDemandQuote(String ticker) {
        try {
            List<ExternalQuoteRecord> yahoo = yahooAdapter.fetchBatchQuotes(List.of(ticker));
            if (!yahoo.isEmpty()) {
                return Optional.of(yahoo.getFirst());
            }
        } catch (RuntimeException ignored) {
            // Fall back to Finnhub
        }
        try {
            return finnhubAdapter.fetchQuote(ticker);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    @Override
    public List<StockOhlcvBar> fetchDailyOhlcv5Y(String ticker) {
        try {
            return yahooAdapter.fetchDailyOhlcv5Y(ticker);
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    @Override
    public FailoverResult<List<ExternalEconomicEventRecord>> fetchEconomicCalendar(LocalDate date) {
        try {
            List<ExternalEconomicEventRecord> nasdaq = nasdaqAdapter.fetchEconomicEvents(date);
            if (!nasdaq.isEmpty()) {
                return new FailoverResult<>(nasdaq, "NASDAQ_PUBLIC", FreshnessStatus.FRESH, null);
            }
        } catch (RuntimeException ignored) {
            // Fall back to FRED official releases
        }

        try {
            List<ExternalEconomicEventRecord> fred = fredAdapter.fetchReleaseDates(date);
            if (!fred.isEmpty()) {
                return new FailoverResult<>(
                    fred,
                    "FRED_FALLBACK",
                    FreshnessStatus.STALE,
                    "Calendário Nasdaq indisponível; exibindo agenda macroeconômica oficial via FRED."
                );
            }
        } catch (RuntimeException ignored) {
            // Fall through to stale-while-revalidate
        }

        return new FailoverResult<>(
            List.of(),
            "STALE_CACHE",
            FreshnessStatus.DEGRADED,
            "Fontes do Calendário Econômico temporariamente indisponíveis; exibindo última agenda válida salva."
        );
    }

    @Override
    public FailoverResult<List<ExternalCorporateNewsRecord>> fetchCorporateNews(
        String ticker,
        LocalDate fromDate,
        LocalDate toDate
    ) {
        try {
            List<ExternalCorporateNewsRecord> items = finnhubAdapter.fetchCompanyNews(ticker, fromDate, toDate);
            return new FailoverResult<>(items, "FINNHUB_COMPANY_NEWS", FreshnessStatus.FRESH, null);
        } catch (RuntimeException ignored) {
            return new FailoverResult<>(
                List.of(),
                "STALE_CACHE",
                FreshnessStatus.DEGRADED,
                "Fonte de notícias corporativas temporariamente indisponível; exibindo últimas notícias válidas."
            );
        }
    }
}
