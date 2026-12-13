package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.MarketScreenerQueryRepository;
import com.cryptostocks.stocks.adapter.out.persistence.MarketScreenerQueryRepository.MarketScreenerCriteria;
import com.cryptostocks.stocks.adapter.out.persistence.MarketScreenerQueryRepository.MarketScreenerPage;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MarketStockRowView;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StocksMarketScreenerService implements StocksMarketUseCase {

    private final MarketScreenerQueryRepository screenerRepository;
    private final TextSanitizerPort textSanitizer;
    private final StocksReadModelSupport support;

    public StocksMarketScreenerService(
        MarketScreenerQueryRepository screenerRepository,
        TextSanitizerPort textSanitizer,
        StocksReadModelSupport support
    ) {
        this.screenerRepository = screenerRepository;
        this.textSanitizer = textSanitizer;
        this.support = support;
    }

    @Override
    @Cacheable(cacheNames = "stocks:market", key = "#query.toString()")
    public MarketPageResult queryMarket(MarketScreenerQuery query) {
        ParsedSort parsedSort = MarketSortField.parse(query.sort());
        String sanitizedSearch = query.search() == null
            ? null
            : textSanitizer.toStrictPlainText(query.search(), 80);
        if (sanitizedSearch != null && sanitizedSearch.isBlank()) {
            sanitizedSearch = null;
        }
        int safePage = Math.max(0, query.page());
        int safeSize = Math.max(1, Math.min(200, query.size()));

        MarketScreenerPage result = screenerRepository.search(new MarketScreenerCriteria(
            sanitizedSearch,
            query.sector(),
            query.peMin(),
            query.peMax(),
            query.roeMin(),
            query.roeMax(),
            query.rsiMin(),
            query.rsiMax(),
            query.dailyChangeMin(),
            query.dailyChangeMax(),
            query.distanceFromHighMin(),
            query.distanceFromHighMax(),
            query.daysToEarningsMax(),
            parsedSort.field().jpqlExpr(),
            parsedSort.ascending(),
            safePage,
            safeSize
        ));

        List<MarketStockRowView> rows = result.rows().stream()
            .map(r -> support.toMarketRow(r.instrument(), r.quote()))
            .toList();

        int totalPages = result.totalElements() == 0
            ? 0
            : (int) ((result.totalElements() + safeSize - 1) / safeSize);

        return new MarketPageResult(
            rows,
            safePage,
            safeSize,
            result.totalElements(),
            totalPages,
            support.loadFreshness("MARKET", CadenceTier.INTRADAY_15M)
        );
    }
}
