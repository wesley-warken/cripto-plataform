package com.cryptostocks.platform.adapter.in.web;

import com.cryptostocks.platform.adapter.in.web.dto.NewsItemResponse;
import com.cryptostocks.platform.adapter.in.web.dto.NewsPageResponse;
import com.cryptostocks.platform.adapter.in.web.dto.NewsRefreshStatusResponse;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsQuery;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.api.FieldViolation;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the curated Market News Hub (/api/v1/news/**).
 * Never exposes JPA entities; validates all query inputs strictly per OpenAPI 3.1 contract.
 */
@RestController
@RequestMapping("/api/v1/news")
public class NewsController {

    private static final Pattern QUERY_PATTERN = Pattern.compile("^[\\p{L}0-9 ._-]{0,80}$");
    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,24}$");

    private final QueryNewsUseCase queryNewsUseCase;

    public NewsController(QueryNewsUseCase queryNewsUseCase) {
        this.queryNewsUseCase = Objects.requireNonNull(queryNewsUseCase, "queryNewsUseCase must not be null");
    }

    @GetMapping
    public NewsPageResponse listMarketNews(
        @RequestParam(name = "q", required = false) String q,
        @RequestParam(name = "symbol", required = false) String symbol,
        @RequestParam(name = "category", required = false) NewsCategory category,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "25") int size
    ) {
        validateListParams(q, symbol, page, size);
        String cleanQ = (q == null || q.isBlank()) ? null : q.trim();
        String cleanSymbol = (symbol == null || symbol.isBlank()) ? null : symbol.trim();
        NewsQuery newsQuery = new NewsQuery(cleanQ, cleanSymbol, category, page, size);
        return NewsPageResponse.from(queryNewsUseCase.listNews(newsQuery));
    }

    @GetMapping("/{id}")
    public NewsItemResponse getNewsItemDetail(@PathVariable("id") UUID id) {
        return NewsItemResponse.from(queryNewsUseCase.getNewsById(id));
    }

    @PostMapping("/refresh")
    public NewsRefreshStatusResponse triggerNewsRefresh() {
        return NewsRefreshStatusResponse.from(queryNewsUseCase.refreshNews());
    }

    private void validateListParams(String q, String symbol, int page, int size) {
        List<FieldViolation> violations = new ArrayList<>();

        if (q != null && !q.isEmpty()) {
            if (q.length() > 80 || !QUERY_PATTERN.matcher(q).matches()) {
                violations.add(new FieldViolation(
                    "q",
                    "O termo de pesquisa deve conter até 80 caracteres alfanuméricos, espaços ou . _ -.",
                    truncateForViolation(q)
                ));
            }
        }

        if (symbol != null && !symbol.isEmpty()) {
            if (symbol.length() > 24 || !SYMBOL_PATTERN.matcher(symbol).matches()) {
                violations.add(new FieldViolation(
                    "symbol",
                    "O ticker do ativo deve conter entre 1 e 24 caracteres [A-Za-z0-9._-].",
                    truncateForViolation(symbol)
                ));
            }
        }

        if (page < 0) {
            violations.add(new FieldViolation(
                "page",
                "O número da página deve ser maior ou igual a 0.",
                String.valueOf(page)
            ));
        }

        if (size < 1 || size > 250) {
            violations.add(new FieldViolation(
                "size",
                "O tamanho da página deve estar entre 1 e 250.",
                String.valueOf(size)
            ));
        }

        if (!violations.isEmpty()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Parâmetros Inválidos",
                "Um ou mais parâmetros de consulta de notícias são inválidos.",
                Map.of("violations", List.copyOf(violations))
            );
        }
    }

    private String truncateForViolation(String raw) {
        String cleaned = raw.replaceAll("[\\r\\n\\t\\p{Cntrl}]", " ").trim();
        return cleaned.length() > 64 ? cleaned.substring(0, 64) + "..." : cleaned;
    }
}
