package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.CompareStocksResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.MarketPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.TickerDetailResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.TickerSearchResponse;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase;
import com.cryptostocks.stocks.application.port.in.StocksMarketUseCase.MarketScreenerQuery;
import com.cryptostocks.stocks.application.port.in.StocksTickerUseCase;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.ChartRange;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/stocks")
public class StocksMarketController {

    private final StocksMarketUseCase marketUseCase;
    private final StocksTickerUseCase tickerUseCase;
    private final OnDemandLookupRateLimiter onDemandRateLimiter;
    private final StocksProblemExceptionHandler problemHandler;

    public StocksMarketController(
        StocksMarketUseCase marketUseCase,
        StocksTickerUseCase tickerUseCase,
        OnDemandLookupRateLimiter onDemandRateLimiter,
        StocksProblemExceptionHandler problemHandler
    ) {
        this.marketUseCase = marketUseCase;
        this.tickerUseCase = tickerUseCase;
        this.onDemandRateLimiter = onDemandRateLimiter;
        this.problemHandler = problemHandler;
    }

    @GetMapping("/market")
    public MarketPageResponse queryMarket(
        @RequestParam(required = false) @Size(max = 80) String search,
        @RequestParam(required = false) SectorCode sector,
        @RequestParam(required = false) String peMin,
        @RequestParam(required = false) String peMax,
        @RequestParam(required = false) String roeMin,
        @RequestParam(required = false) String roeMax,
        @RequestParam(required = false) String rsiMin,
        @RequestParam(required = false) String rsiMax,
        @RequestParam(required = false) String dailyChangeMin,
        @RequestParam(required = false) String dailyChangeMax,
        @RequestParam(required = false) String distanceFromHighMin,
        @RequestParam(required = false) String distanceFromHighMax,
        @RequestParam(required = false) @Min(0) @Max(365) Integer daysToEarningsMax,
        @RequestParam(defaultValue = "marketCapUsd,desc") String sort,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        MarketScreenerQuery query = new MarketScreenerQuery(
            search,
            sector,
            parseDecimal(peMin, "peMin"),
            parseDecimal(peMax, "peMax"),
            parseDecimal(roeMin, "roeMin"),
            parseDecimal(roeMax, "roeMax"),
            parseDecimal(rsiMin, "rsiMin"),
            parseDecimal(rsiMax, "rsiMax"),
            parseDecimal(dailyChangeMin, "dailyChangeMin"),
            parseDecimal(dailyChangeMax, "dailyChangeMax"),
            parseDecimal(distanceFromHighMin, "distanceFromHighMin"),
            parseDecimal(distanceFromHighMax, "distanceFromHighMax"),
            daysToEarningsMax,
            sort,
            page,
            size
        );
        return MarketPageResponse.from(marketUseCase.queryMarket(query));
    }

    @GetMapping("/tickers/search")
    public TickerSearchResponse searchTickers(
        @RequestParam @NotBlank @Size(min = 1, max = 60) String q,
        @RequestParam(defaultValue = "false") boolean includeOnDemand,
        @RequestParam(defaultValue = "10") @Min(1) @Max(25) int limit,
        HttpServletRequest request
    ) {
        if (includeOnDemand) {
            onDemandRateLimiter.checkOrThrow(request);
        }
        return TickerSearchResponse.from(tickerUseCase.searchTickers(q, includeOnDemand, limit));
    }

    @GetMapping("/tickers/{ticker}")
    public TickerDetailResponse getTickerDetail(
        @PathVariable String ticker,
        @RequestParam(defaultValue = "FIVE_YEARS") ChartRange chartRange,
        HttpServletRequest request
    ) {
        if (!tickerUseCase.isTickerCachedLocally(ticker)) {
            onDemandRateLimiter.checkOrThrow(request);
        }
        return TickerDetailResponse.from(tickerUseCase.getTickerDetail(ticker, chartRange));
    }

    @GetMapping("/compare")
    public CompareStocksResponse compareStocks(
        @RequestParam List<String> tickers,
        @RequestParam(defaultValue = "ONE_YEAR") ChartRange range
    ) {
        return CompareStocksResponse.from(tickerUseCase.compareStocks(tickers, range));
    }

    @ExceptionHandler(StocksDomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        return problemHandler.toProblemResponse(ex, request);
    }

    private BigDecimal parseDecimal(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (!trimmed.matches("^-?\\d+(\\.\\d+)?$")) {
            throw StocksDomainException.validationError("Valor decimal inválido para " + fieldName + ".");
        }
        return new BigDecimal(trimmed);
    }
}
