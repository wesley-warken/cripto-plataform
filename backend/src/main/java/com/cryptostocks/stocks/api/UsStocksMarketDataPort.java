package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Public Spring Modulith port consumed by 001-portfolio, 005-bubble-heatmap,
 * and 006-technicalanalysis to share US Top 200 snapshots, 5Y daily OHLCV history,
 * and the Single Source of Truth NYSE/Nasdaq holiday & market session calendar.
 */
public interface UsStocksMarketDataPort {

    /**
     * Returns the Top 200 US stocks universe snapshot for 005 Bubble and 006 ranked catalog.
     */
    UsStocksUniverseSnapshotDto getTop200BubbleSnapshot();

    /**
     * Returns chronologically ordered daily OHLCV bars from st_stock_ohlcv_daily.
     */
    List<StockDailyOhlcvDto> getDailyOhlcvHistory(String ticker, LocalDate fromDate, LocalDate toDate);

    /**
     * Returns consolidated batch of the latest N trading days for Top 200 US stocks.
     */
    Map<String, List<StockDailyOhlcvDto>> getTop200DailyOhlcvBatch(int tradingDays);

    /**
     * Single Source of Truth (America/New_York + st_us_market_holiday):
     * deterministically evaluates whether atUtc falls on a NYSE/Nasdaq trading day,
     * official holiday, and current market session state.
     */
    UsMarketSessionStatusDto getUsMarketSessionStatus(Instant atUtc);
}
