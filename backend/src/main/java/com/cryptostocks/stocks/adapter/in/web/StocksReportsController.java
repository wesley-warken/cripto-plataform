package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.AccelerationPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.DailyReportDetailResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.ReportsPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.SubviewsStatusResponse;
import com.cryptostocks.stocks.application.port.in.StocksIntelligenceUseCase;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
public class StocksReportsController {

    private final StocksIntelligenceUseCase intelligenceUseCase;
    private final StocksProblemExceptionHandler problemHandler;

    public StocksReportsController(
        StocksIntelligenceUseCase intelligenceUseCase,
        StocksProblemExceptionHandler problemHandler
    ) {
        this.intelligenceUseCase = intelligenceUseCase;
        this.problemHandler = problemHandler;
    }

    @GetMapping("/acceleration")
    public AccelerationPageResponse getAcceleration(
        @RequestParam(defaultValue = "ALL") String stage,
        @RequestParam(required = false) @Min(0) @Max(100) Integer minScore,
        @RequestParam(required = false) SectorCode sector,
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return AccelerationPageResponse.from(intelligenceUseCase.getAccelerationCards(
            stage, minScore, sector, q, page, size
        ));
    }

    @GetMapping("/reports")
    public ReportsPageResponse listReports(
        @RequestParam(defaultValue = "ALL") String editionType,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return ReportsPageResponse.from(intelligenceUseCase.listReports(
            editionType, dateFrom, dateTo, page, size
        ));
    }

    @GetMapping("/reports/{id}")
    public DailyReportDetailResponse getReportById(@PathVariable UUID id) {
        return DailyReportDetailResponse.from(intelligenceUseCase.getReportById(id));
    }

    @GetMapping("/status")
    public SubviewsStatusResponse getSubviewsStatus() {
        return SubviewsStatusResponse.from(intelligenceUseCase.getSubviewsStatus());
    }

    @ExceptionHandler(StocksDomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        return problemHandler.toProblemResponse(ex, request);
    }
}
