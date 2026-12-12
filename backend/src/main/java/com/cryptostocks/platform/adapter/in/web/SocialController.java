package com.cryptostocks.platform.adapter.in.web;

import com.cryptostocks.platform.adapter.in.web.dto.SocialAssetDetailResponse;
import com.cryptostocks.platform.adapter.in.web.dto.SocialRankingPageResponse;
import com.cryptostocks.platform.adapter.in.web.dto.SocialSourcesStatusResponse;
import com.cryptostocks.platform.application.port.in.QuerySocialUseCase;
import com.cryptostocks.shared.adapter.web.SortWhitelistResolver;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for US2 Social Intelligence (/api/v1/social/**).
 * Strictly exposes immutable Java record DTOs, enforces SortWhitelistResolver and input regex bounds.
 */
@RestController
@RequestMapping("/api/v1/social")
public class SocialController {

    private static final Pattern QUERY_PATTERN = Pattern.compile("^[\\p{L}0-9 ._-]{0,60}$");
    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,24}$");
    private static final int MAX_PAGE_SIZE = 250;

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
        "rank", "rankPosition",
        "engagementScore", "engagementScore",
        "mentionCount", "mentionCount",
        "interactionCount", "interactionCount",
        "activityDeltaPct", "activityDeltaPct"
    );
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "rankPosition");

    private final QuerySocialUseCase querySocialUseCase;
    private final SortWhitelistResolver sortWhitelistResolver;

    public SocialController(
        QuerySocialUseCase querySocialUseCase,
        SortWhitelistResolver sortWhitelistResolver
    ) {
        this.querySocialUseCase = Objects.requireNonNull(querySocialUseCase, "querySocialUseCase must not be null");
        this.sortWhitelistResolver = Objects.requireNonNull(
            sortWhitelistResolver,
            "sortWhitelistResolver must not be null"
        );
    }

    @GetMapping("/ranking")
    public SocialRankingPageResponse listSocialRanking(
        @RequestParam(name = "q", required = false) String q,
        @RequestParam(name = "sort", required = false, defaultValue = "rank,asc") String sort,
        @RequestParam(name = "page", required = false, defaultValue = "0") int page,
        @RequestParam(name = "size", required = false, defaultValue = "25") int size
    ) {
        validateQuery(q);
        validatePagination(page, size);

        Sort resolvedSort = sortWhitelistResolver.resolve(sort, ALLOWED_SORT_FIELDS, DEFAULT_SORT);
        Sort.Order order = resolvedSort.iterator().next();
        var view = querySocialUseCase.listRanking(
            q,
            order.getProperty(),
            order.isAscending(),
            page,
            size
        );
        return SocialRankingPageResponse.from(view);
    }

    @GetMapping("/assets/{symbol}")
    public SocialAssetDetailResponse getSocialAssetDetail(@PathVariable("symbol") String symbol) {
        if (symbol == null || !SYMBOL_PATTERN.matcher(symbol).matches()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Símbolo Inválido",
                "O ticker do criptoativo deve conter de 1 a 24 caracteres válidos ([A-Za-z0-9._-])."
            );
        }
        return SocialAssetDetailResponse.from(querySocialUseCase.getAssetDetail(symbol));
    }

    @GetMapping("/sources/status")
    public SocialSourcesStatusResponse getSocialSourcesStatus() {
        return SocialSourcesStatusResponse.from(querySocialUseCase.getSourcesStatus());
    }

    @PostMapping("/sources/refresh")
    public SocialSourcesStatusResponse triggerSocialSourcesRefresh() {
        return SocialSourcesStatusResponse.from(querySocialUseCase.refreshSources());
    }

    private void validateQuery(String q) {
        if (q != null && !QUERY_PATTERN.matcher(q).matches()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Parâmetro de Busca Inválido",
                "O parâmetro de busca q deve conter no máximo 60 caracteres alfanuméricos válidos."
            );
        }
    }

    private void validatePagination(int page, int size) {
        if (page < 0) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Paginação Inválida",
                "O parâmetro page deve ser maior ou igual a 0."
            );
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Paginação Inválida",
                "O parâmetro size deve estar entre 1 e 250."
            );
        }
    }
}
