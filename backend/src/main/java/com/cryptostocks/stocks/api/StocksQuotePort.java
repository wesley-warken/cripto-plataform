package com.cryptostocks.stocks.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Public Spring Modulith port consumed primarily by 001-portfolio-cripto-stocks
 * to evaluate US stock holdings and autocomplete US tickers without duplicated HTTP calls.
 */
public interface StocksQuotePort {

    /**
     * Returns the latest cached/persisted spot quote for a collection of US stock tickers.
     */
    Map<String, StockSpotQuoteDto> getLatestQuotes(Collection<String> tickers);

    /**
     * Returns spot quote for a ticker, executing a guarded on-demand lookup when not present
     * in st_stock_instrument.
     */
    Optional<StockSpotQuoteDto> getOrFetchQuoteOnDemand(String ticker);

    /**
     * Quick search by ticker or company name for US equities autocomplete.
     */
    List<StockSearchResultDto> searchUsStocks(String query, int limit);
}
