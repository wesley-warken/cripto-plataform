package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.domain.model.StocksDomainException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Converts StocksDomainException into canonical RFC 9457 ProblemDetail responses
 * with Stocks-specific error codes (COMPARE_LIMIT_EXCEEDED, DUPLICATE_TICKER_IN_COMPARE,
 * INVALID_SORT_FIELD, RATE_LIMIT_EXCEEDED + Retry-After, etc.).
 */
@Component
public class StocksProblemExceptionHandler {

    private final Clock clock;

    public StocksProblemExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    public ResponseEntity<ProblemDetail> toProblemResponse(
        StocksDomainException ex,
        HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(ex.httpStatus());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setType(URI.create(ex.errorCode().typeUri()));
        problem.setTitle(ex.title());
        problem.setInstance(URI.create(safeInstance(request)));
        problem.setProperty("code", ex.errorCode().name());
        problem.setProperty("timestamp", Instant.now(clock).toString());
        problem.setProperty("traceId", currentTraceId());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        for (Map.Entry<String, Object> entry : ex.extensions().entrySet()) {
            problem.setProperty(entry.getKey(), entry.getValue());
            if ("retryAfterSeconds".equals(entry.getKey()) && entry.getValue() instanceof Number seconds) {
                headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1L, seconds.longValue())));
            }
        }
        return new ResponseEntity<>(problem, headers, status);
    }

    private String safeInstance(HttpServletRequest request) {
        if (request == null || request.getRequestURI() == null || request.getRequestURI().isBlank()) {
            return "/";
        }
        return request.getRequestURI().replaceAll("[\\r\\n\\p{Cntrl}]", "");
    }

    private String currentTraceId() {
        String mdcTrace = MDC.get("traceId");
        if (mdcTrace != null && !mdcTrace.isBlank()) {
            return mdcTrace;
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
