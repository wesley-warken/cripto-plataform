package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.HighlightsExpandedResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.OverviewResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.SectorDetailResponse;
import com.cryptostocks.stocks.application.port.in.StocksOverviewUseCase;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.HighlightCategory;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@RequestMapping("/api/v1/stocks/overview")
public class StocksOverviewController {

    private final StocksOverviewUseCase overviewUseCase;
    private final StocksProblemExceptionHandler problemHandler;

    public StocksOverviewController(
        StocksOverviewUseCase overviewUseCase,
        StocksProblemExceptionHandler problemHandler
    ) {
        this.overviewUseCase = overviewUseCase;
        this.problemHandler = problemHandler;
    }

    @GetMapping
    public OverviewResponse getOverview(
        @RequestParam(defaultValue = "DAY") SectorPeriod sectorPeriod
    ) {
        return OverviewResponse.from(overviewUseCase.getOverview(sectorPeriod));
    }

    @GetMapping("/highlights/{category}")
    public HighlightsExpandedResponse getExpandedHighlights(
        @PathVariable HighlightCategory category,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return HighlightsExpandedResponse.from(overviewUseCase.getExpandedHighlights(category, page, size));
    }

    @GetMapping("/sectors/{sector}")
    public SectorDetailResponse getSectorConstituents(
        @PathVariable SectorCode sector,
        @RequestParam(defaultValue = "DAY") SectorPeriod period
    ) {
        return SectorDetailResponse.from(overviewUseCase.getSectorConstituents(sector, period));
    }

    @ExceptionHandler(StocksDomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        return problemHandler.toProblemResponse(ex, request);
    }
}
