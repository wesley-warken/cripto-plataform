package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.DividendsPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.EtfConstituentsResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.EtfsPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.FundHoldingsResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.FundsPageResponse;
import com.cryptostocks.stocks.adapter.in.web.dto.StocksWebDtos.InsidersPageResponse;
import com.cryptostocks.stocks.application.port.in.StocksInstitutionalUseCase;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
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
public class StocksInstitutionalController {

    private final StocksInstitutionalUseCase institutionalUseCase;
    private final StocksProblemExceptionHandler problemHandler;

    public StocksInstitutionalController(
        StocksInstitutionalUseCase institutionalUseCase,
        StocksProblemExceptionHandler problemHandler
    ) {
        this.institutionalUseCase = institutionalUseCase;
        this.problemHandler = problemHandler;
    }

    @GetMapping("/insiders")
    public InsidersPageResponse getInsiders(
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(required = false) @Size(max = 12) String ticker,
        @RequestParam(defaultValue = "ALL") String transactionType,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @RequestParam(defaultValue = "transactionDate,desc") String sort,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return InsidersPageResponse.from(institutionalUseCase.getInsiders(
            q, ticker, transactionType, dateFrom, dateTo, sort, page, size
        ));
    }

    @GetMapping("/funds")
    public FundsPageResponse listFunds(
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return FundsPageResponse.from(institutionalUseCase.listFunds(q, page, size));
    }

    @GetMapping("/funds/{id}/holdings")
    public FundHoldingsResponse getFundHoldings(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "ALL") String changeType,
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return FundHoldingsResponse.from(institutionalUseCase.getFundHoldings(id, changeType, q, page, size));
    }

    @GetMapping("/etfs")
    public EtfsPageResponse listEtfs(
        @RequestParam(defaultValue = "ALL") String category,
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return EtfsPageResponse.from(institutionalUseCase.listEtfs(category, q, page, size));
    }

    @GetMapping("/etfs/{ticker}/constituents")
    public EtfConstituentsResponse getEtfConstituents(
        @PathVariable String ticker,
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return EtfConstituentsResponse.from(institutionalUseCase.getEtfConstituents(ticker, q, page, size));
    }

    @GetMapping("/dividends")
    public DividendsPageResponse getDividends(
        @RequestParam(required = false) @Size(max = 80) String q,
        @RequestParam(required = false) String minYield,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        @RequestParam(defaultValue = "annualizedYieldPct,desc") String sort,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        BigDecimal parsedMinYield = null;
        if (minYield != null && !minYield.isBlank()) {
            String trimmed = minYield.trim();
            if (!trimmed.matches("^-?\\d+(\\.\\d+)?$")) {
                throw StocksDomainException.badRequest("minYield deve ser um número decimal válido.");
            }
            parsedMinYield = new BigDecimal(trimmed);
        }
        return DividendsPageResponse.from(institutionalUseCase.getDividends(
            q, parsedMinYield, dateFrom, dateTo, sort, page, size
        ));
    }

    @ExceptionHandler(StocksDomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        return problemHandler.toProblemResponse(ex, request);
    }
}
