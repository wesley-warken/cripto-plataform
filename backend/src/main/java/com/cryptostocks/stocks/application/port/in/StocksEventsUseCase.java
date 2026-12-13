package com.cryptostocks.stocks.application.port.in;

import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EarningsEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EconomicEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsHorizon;
import java.time.LocalDate;
import java.util.List;

public interface StocksEventsUseCase {

    EarningsPageResult getEarnings(EarningsHorizon horizon, String status, String search, int page, int size);

    NewsPageResult getNews(String q, String ticker, int page, int size);

    EconomicCalendarResult getEconomicCalendar(
        LocalDate date,
        LocalDate dateFrom,
        LocalDate dateTo,
        List<Integer> importance
    );

    record EarningsPageResult(
        EarningsHorizon horizon,
        List<EarningsEventView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record NewsPageResult(
        List<StockNewsView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        FreshnessView freshness
    ) {
    }

    record EconomicCalendarResult(
        String displayTimezone,
        List<EconomicEventView> items,
        String emptyPeriodMessagePtBr,
        FreshnessView freshness
    ) {
    }
}
