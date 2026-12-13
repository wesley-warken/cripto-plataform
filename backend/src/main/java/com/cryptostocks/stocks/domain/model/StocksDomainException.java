package com.cryptostocks.stocks.domain.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure domain exception for Stocks Intelligence (004) mapped to canonical RFC 9457 ProblemDetail.
 */
public class StocksDomainException extends RuntimeException {

    private final StocksErrorCode errorCode;
    private final int httpStatus;
    private final String title;
    private final Map<String, Object> extensions;

    public StocksDomainException(StocksErrorCode errorCode, int httpStatus, String title, String detail) {
        this(errorCode, httpStatus, title, detail, Map.of());
    }

    public StocksDomainException(
        StocksErrorCode errorCode,
        int httpStatus,
        String title,
        String detail,
        Map<String, Object> extensions
    ) {
        super(Objects.requireNonNull(detail, "detail must not be null"));
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode must not be null");
        this.httpStatus = httpStatus;
        this.title = Objects.requireNonNull(title, "title must not be null");
        this.extensions = extensions == null || extensions.isEmpty()
            ? Map.of()
            : Collections.unmodifiableMap(new LinkedHashMap<>(extensions));
    }

    public StocksErrorCode errorCode() {
        return errorCode;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String title() {
        return title;
    }

    public Map<String, Object> extensions() {
        return extensions;
    }

    public static StocksDomainException validationError(String detail) {
        return new StocksDomainException(StocksErrorCode.VALIDATION_ERROR, 422, "Parâmetros Inválidos", detail);
    }

    public static StocksDomainException badRequest(String detail) {
        return new StocksDomainException(StocksErrorCode.VALIDATION_ERROR, 400, "Requisição Inválida", detail);
    }

    public static StocksDomainException notFound(String detail) {
        return new StocksDomainException(StocksErrorCode.RESOURCE_NOT_FOUND, 404, "Recurso Não Encontrado", detail);
    }

    public static StocksDomainException compareLimitExceeded(String detail) {
        return new StocksDomainException(
            StocksErrorCode.COMPARE_LIMIT_EXCEEDED,
            422,
            "Limite de Comparação Excedido",
            detail
        );
    }

    public static StocksDomainException duplicateTickerInCompare(String ticker) {
        return new StocksDomainException(
            StocksErrorCode.DUPLICATE_TICKER_IN_COMPARE,
            422,
            "Ticker Duplicado na Comparação",
            "O ticker " + ticker + " foi informado mais de uma vez. Informe entre 1 e 3 ações distintas."
        );
    }

    public static StocksDomainException invalidSortField(String rawSort) {
        return new StocksDomainException(
            StocksErrorCode.INVALID_SORT_FIELD,
            422,
            "Campo de Ordenação Não Permitido",
            "O critério de ordenação informado não pertence à lista permitida."
        );
    }

    public static StocksDomainException rateLimitExceeded(long retryAfterSeconds) {
        long clamped = Math.max(1L, retryAfterSeconds);
        return new StocksDomainException(
            StocksErrorCode.RATE_LIMIT_EXCEEDED,
            429,
            "Limite de Consultas Sob Demanda Atingido",
            "Limite temporário de consultas sob demanda atingido. Aguarde antes de tentar novamente.",
            Map.of("retryAfterSeconds", clamped)
        );
    }

    public static StocksDomainException upstreamUnavailable(String detail) {
        return new StocksDomainException(
            StocksErrorCode.UPSTREAM_UNAVAILABLE,
            503,
            "Fonte Pública Temporariamente Indisponível",
            detail
        );
    }

    public enum StocksErrorCode {
        VALIDATION_ERROR("validation-error"),
        RESOURCE_NOT_FOUND("resource-not-found"),
        COMPARE_LIMIT_EXCEEDED("compare-limit-exceeded"),
        DUPLICATE_TICKER_IN_COMPARE("duplicate-ticker-in-compare"),
        INVALID_SORT_FIELD("invalid-sort-field"),
        RATE_LIMIT_EXCEEDED("rate-limit-exceeded"),
        UPSTREAM_UNAVAILABLE("upstream-unavailable");

        private final String slug;

        StocksErrorCode(String slug) {
            this.slug = slug;
        }

        public String typeUri() {
            return "https://cryptostocks.local/errors/" + slug;
        }
    }
}
