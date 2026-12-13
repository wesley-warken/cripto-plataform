package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.EarningsPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.EconomicCalendarResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.NewsPageResponse;
import com.cryptostocks.stocks.application.port.in.StocksEventsUseCase;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsHorizon;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/stocks")
public class StocksEventsController {

    private final StocksEventsUseCase eventsUseCase;
    private final StocksProblemExceptionHandler problemHandler;

    public StocksEventsController(
        StocksEventsUseCase eventsUseCase,
        StocksProblemExceptionHandler problemHandler
    ) {
        this.eventsUseCase = eventsUseCase;
        this.problemHandler = problemHandler;
    }

    @GetMapping("/earnings")
    public EarningsPageResponse getEarnings(
        @RequestParam(defaultValue = "TODAY") EarningsHorizon horizon,
        @RequestParam(defaultValue = "ALL") String status,
        @RequestParam(required = false) @Size(max = 80) String search,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return EarningsPageResponse.from(eventsUseCase.getEarnings(horizon, status, search, page, size));
    }

    @GetMapping("/news")
    public NewsPageResponse getNews(
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(required = false) @Size(max = 12) String ticker,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return NewsPageResponse.from(eventsUseCase.getNews(q, ticker, page, size));
    }

    @GetMapping("/economic-calendar")
    public EconomicCalendarResponse getEconomicCalendar(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @RequestParam(required = false) List<Integer> importance
    ) {
        return EconomicCalendarResponse.from(eventsUseCase.getEconomicCalendar(date, dateFrom, dateTo, importance));
    }

    @ExceptionHandler(StocksDomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        return problemHandler.toProblemResponse(ex, request);
    }
}
