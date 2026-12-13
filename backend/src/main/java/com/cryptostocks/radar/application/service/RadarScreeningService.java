package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.application.port.in.QueryRadarViewUseCase;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort.SnapshotPage;
import com.cryptostocks.radar.domain.enums.EmptyReason;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.filter.RadarFilterValidationException;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.shared.api.FieldViolation;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.FavoritePort;
import com.cryptostocks.shared.port.FxRatePort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Composable AND screening query service serving all 11 Radar views with strict
 * anti-SQLi whitelist validation, FX monetary alignment, unified crypto favorites,
 * and deterministic NULLS LAST pagination.
 */
@Service
@Transactional(readOnly = true)
public class RadarScreeningService implements QueryRadarViewUseCase {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);

    private final RadarSnapshotRepositoryPort snapshotRepository;
    private final FavoritePort favoritePort;
    private final CurrencyPreferencePort currencyPreferencePort;
    private final FxRatePort fxRatePort;
    private final TextSanitizerPort textSanitizer;
    private final RadarFilterValidator filterValidator = new RadarFilterValidator();

    public RadarScreeningService(
        RadarSnapshotRepositoryPort snapshotRepository,
        FavoritePort favoritePort,
        CurrencyPreferencePort currencyPreferencePort,
        FxRatePort fxRatePort,
        TextSanitizerPort textSanitizer
    ) {
        this.snapshotRepository = snapshotRepository;
        this.favoritePort = favoritePort;
        this.currencyPreferencePort = currencyPreferencePort;
        this.fxRatePort = fxRatePort;
        this.textSanitizer = textSanitizer;
    }

    @Override
    public RadarQueryResult queryView(RadarQueryCommand command) {
        CurrencyCode currency = command.requestedCurrency() != null
            ? command.requestedCurrency()
            : currencyPreferencePort.currentPreferredCurrency();
        if (currency == null) {
            currency = CurrencyCode.USD;
        }

        BigDecimal usdToDisplayRate = resolveUsdToCurrencyRate(currency);
        BigDecimal displayToUsdRate = usdToDisplayRate.compareTo(BigDecimal.ONE) == 0
            ? BigDecimal.ONE
            : BigDecimal.ONE.divide(usdToDisplayRate, MC);

        String sanitizedSearch = command.search() != null && !command.search().isBlank()
            ? textSanitizer.toStrictPlainText(command.search(), 40)
            : null;

        FilterAst ast;
        try {
            ast = filterValidator.validateAndCompile(
                command.viewKey(),
                command.conditions(),
                command.favoritesOnly(),
                sanitizedSearch,
                command.sort(),
                command.page(),
                command.size(),
                command.maType(),
                command.onlyTriggered(),
                displayToUsdRate
            );
        } catch (RadarFilterValidationException ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Parâmetros de Filtro ou Ordenação Inválidos",
                ex.getMessage(),
                Map.of("violations", List.of(new FieldViolation(
                    ex.field(),
                    ex.getMessage(),
                    ex.rejectedValue() != null ? textSanitizer.sanitizeForLog(ex.rejectedValue()) : null
                )))
            );
        }

        Set<String> favoriteSymbols = favoritePort.listFavoriteSymbols(MarketType.CRYPTO).stream()
            .map(AssetSymbol::value)
            .collect(Collectors.toUnmodifiableSet());

        SnapshotPage pageResult = snapshotRepository.querySnapshots(ast, favoriteSymbols);
        Optional<CycleExecution> latestCycle = snapshotRepository.findLatestCycle();

        Instant asOf = resolveAsOf(pageResult.items(), latestCycle);
        boolean stale = resolveStale(pageResult.items(), latestCycle);
        RadarFreshnessStatus dataStatus = resolveDataStatus(pageResult.items(), latestCycle, stale);

        EmptyReason emptyReason = null;
        if (pageResult.items().isEmpty()) {
            if (ast.favoritesOnly() && favoriteSymbols.isEmpty()) {
                emptyReason = EmptyReason.NO_FAVORITES_SELECTED;
            } else if (latestCycle.isEmpty() && !ast.contradictory() && ast.conditions().isEmpty()) {
                emptyReason = EmptyReason.NO_DATA_YET;
            } else {
                emptyReason = EmptyReason.NO_MATCHING_ASSETS;
            }
        }

        return new RadarQueryResult(
            pageResult.items(),
            favoriteSymbols,
            ast.page(),
            ast.size(),
            pageResult.totalElements(),
            pageResult.totalPages(),
            asOf,
            stale,
            dataStatus,
            currency,
            usdToDisplayRate,
            ast.favoritesOnly(),
            ast.conditions().size(),
            ast.contradictory(),
            emptyReason,
            ast.maType() != null ? ast.maType() : MovingAverageType.EMA,
            RadarConstants.NON_ADVISORY_NOTICE
        );
    }

    @Override
    public RadarMetadataSummary getMetadata() {
        List<AssetTechnicalSnapshot> all = snapshotRepository.findAllSnapshots();
        Optional<CycleExecution> latestCycle = snapshotRepository.findLatestCycle();
        int universeSize = all.isEmpty() ? 250 : all.size();
        Instant latestAsOf = latestCycle.map(CycleExecution::asOf).orElse(null);
        RadarFreshnessStatus status = latestCycle.isEmpty()
            ? RadarFreshnessStatus.UNAVAILABLE
            : (resolveStale(all, latestCycle) ? RadarFreshnessStatus.STALE : RadarFreshnessStatus.FRESH);

        return new RadarMetadataSummary(
            universeSize,
            RadarConstants.INDICATOR_CADENCE_MINUTES,
            RadarConstants.MACRO_CADENCE_MINUTES,
            latestAsOf,
            status,
            RadarConstants.NON_ADVISORY_NOTICE
        );
    }

    private BigDecimal resolveUsdToCurrencyRate(CurrencyCode currency) {
        if (currency == CurrencyCode.USD) {
            return BigDecimal.ONE;
        }
        try {
            FxRatePort.FxRateSnapshot fx = fxRatePort.getLatestRate(CurrencyCode.USD, currency);
            if (fx != null && fx.rate() != null && fx.rate().signum() > 0) {
                return fx.rate();
            }
        } catch (RuntimeException ignored) {
            // Fall back safely to 1.0 when FX rate is unavailable
        }
        return BigDecimal.ONE;
    }

    private Instant resolveAsOf(List<AssetTechnicalSnapshot> items, Optional<CycleExecution> latestCycle) {
        if (!items.isEmpty()) {
            return items.get(0).asOf();
        }
        return latestCycle.map(CycleExecution::asOf).orElse(null);
    }

    private boolean resolveStale(List<AssetTechnicalSnapshot> items, Optional<CycleExecution> latestCycle) {
        for (AssetTechnicalSnapshot s : items) {
            if (s.dataStatus() == RadarFreshnessStatus.STALE) {
                return true;
            }
        }
        return latestCycle.map(c -> c.assetsDegraded() > 0).orElse(false);
    }

    private RadarFreshnessStatus resolveDataStatus(
        List<AssetTechnicalSnapshot> items,
        Optional<CycleExecution> latestCycle,
        boolean stale
    ) {
        if (items.isEmpty() && latestCycle.isEmpty()) {
            return RadarFreshnessStatus.UNAVAILABLE;
        }
        return stale ? RadarFreshnessStatus.STALE : RadarFreshnessStatus.FRESH;
    }
}
