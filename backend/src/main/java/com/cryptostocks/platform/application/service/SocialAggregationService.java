package com.cryptostocks.platform.application.service;

import com.cryptostocks.platform.application.port.in.QuerySocialUseCase;
import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort;
import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort.RawAssetSocialMetrics;
import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort.RawInfluencerProfile;
import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort.SocialFeedFetchResult;
import com.cryptostocks.platform.application.port.out.SocialRepositoryPort;
import com.cryptostocks.platform.application.port.out.SocialRepositoryPort.SocialSignalPageSlice;
import com.cryptostocks.platform.domain.social.EngagementScoreCalculator;
import com.cryptostocks.platform.domain.social.SocialInfluencer;
import com.cryptostocks.platform.domain.social.SocialSignal;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.domain.QuotePairResolution;
import com.cryptostocks.shared.event.SocialCycleCompletedEvent;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Social intelligence aggregation and query service.
 * External provider HTTP calls strictly execute OUTSIDE database transactions;
 * persistence and SocialCycleCompletedEvent outbox publication run in short transactions.
 */
@Service
public class SocialAggregationService implements QuerySocialUseCase {

    public static final int CADENCE_MINUTES = 30;
    public static final String NON_ADVISORY_NOTICE =
        "Métricas sociais e perfis públicos têm caráter estritamente informativo e de apoio à decisão autônoma. "
            + "Não constituem recomendação de compra, venda ou alocação financeira.";

    private static final Logger log = LoggerFactory.getLogger(SocialAggregationService.class);
    private static final int MAX_INFLUENCERS_PER_ASSET = 15;

    private final List<SocialFeedProviderPort> feedProviders;
    private final SocialRepositoryPort socialRepository;
    private final CurrencyPreferencePort currencyPreferencePort;
    private final TextSanitizerPort textSanitizer;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate writeTxTemplate;
    private final TransactionTemplate readTxTemplate;
    private final Clock clock;

    public SocialAggregationService(
        List<SocialFeedProviderPort> feedProviders,
        SocialRepositoryPort socialRepository,
        CurrencyPreferencePort currencyPreferencePort,
        TextSanitizerPort textSanitizer,
        ApplicationEventPublisher eventPublisher,
        PlatformTransactionManager transactionManager,
        Clock clock
    ) {
        this.feedProviders = feedProviders == null ? List.of() : List.copyOf(feedProviders);
        this.socialRepository = Objects.requireNonNull(socialRepository, "socialRepository must not be null");
        this.currencyPreferencePort = Objects.requireNonNull(currencyPreferencePort, "currencyPreferencePort must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        Objects.requireNonNull(transactionManager, "transactionManager must not be null");
        this.writeTxTemplate = new TransactionTemplate(transactionManager);
        this.readTxTemplate = new TransactionTemplate(transactionManager);
        this.readTxTemplate.setReadOnly(true);
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public SocialRankingView listRanking(
        String query,
        String sortProperty,
        boolean ascending,
        int page,
        int size
    ) {
        String normalizedQuery = normalizeQuery(query);
        SocialSignalPageSlice slice = socialRepository.findSignals(normalizedQuery, sortProperty, ascending, page, size);
        List<SocialSourceStatus> sourceStatuses = socialRepository.findAllSourceStatuses();
        CurrencyCode preferredCurrency = currencyPreferencePort.currentPreferredCurrency();

        List<SocialSignalWithNavigation> enrichedItems = slice.items().stream()
            .map(signal -> new SocialSignalWithNavigation(
                signal,
                resolveCryptoNavigation(signal.assetSymbol(), preferredCurrency)
            ))
            .toList();

        Instant asOf = resolveAsOf(slice.items(), sourceStatuses);
        boolean anyStaleSignal = slice.items().stream().anyMatch(SocialSignal::stale);
        boolean hasOperationalSource = hasOperationalSource(sourceStatuses);
        boolean stale = anyStaleSignal || (!hasOperationalSource && !slice.items().isEmpty());
        DataFreshnessStatus dataStatus = computeDataStatus(sourceStatuses, !slice.items().isEmpty(), stale);

        PageResult<SocialSignalWithNavigation> pageResult = new PageResult<>(
            enrichedItems,
            slice.page(),
            slice.size(),
            slice.totalElements(),
            slice.totalPages(),
            asOf,
            stale,
            dataStatus,
            preferredCurrency
        );
        return new SocialRankingView(pageResult, sourceStatuses, NON_ADVISORY_NOTICE);
    }

    @Override
    @Transactional(readOnly = true)
    public SocialAssetDetailView getAssetDetail(String rawSymbol) {
        AssetSymbol assetSymbol = parseAssetSymbol(rawSymbol);
        SocialSignal signal = socialRepository.findSignalBySymbol(assetSymbol.value())
            .orElseThrow(() -> new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Ativo Social Não Encontrado",
                "Nenhum sinal social encontrado para o criptoativo " + assetSymbol.value() + "."
            ));

        CurrencyCode preferredCurrency = currencyPreferencePort.currentPreferredCurrency();
        QuotePairResolution navigation = resolveCryptoNavigation(signal.assetSymbol(), preferredCurrency);
        List<SocialInfluencer> influencers = socialRepository.findInfluencersBySymbol(signal.assetSymbol());
        List<SocialSourceStatus> sourceStatuses = socialRepository.findAllSourceStatuses();

        return new SocialAssetDetailView(
            new SocialSignalWithNavigation(signal, navigation),
            influencers,
            sourceStatuses,
            NON_ADVISORY_NOTICE
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SocialSourcesOverview getSourcesStatus() {
        List<SocialSourceStatus> statuses = socialRepository.findAllSourceStatuses();
        List<SocialSignal> signals = socialRepository.findAllSignals();
        boolean hasSignals = !signals.isEmpty();
        boolean stale = hasSignals && signals.stream().anyMatch(SocialSignal::stale);
        DataFreshnessStatus overall = computeDataStatus(statuses, hasSignals, stale);
        return new SocialSourcesOverview(overall, CADENCE_MINUTES, statuses, Instant.now(clock));
    }

    @Override
    public SocialSourcesOverview refreshSources() {
        return runAggregationCycle();
    }

    /**
     * Executes a complete social intelligence refresh cycle:
     * 1. Short read-only tx to snapshot previous scores & source statuses.
     * 2. Out-of-transaction external provider HTTP fetches (never holding a DB connection).
     * 3. Short write tx to persist statuses, signals, influencers (or mark stale) and publish SocialCycleCompletedEvent.
     */
    public SocialSourcesOverview runAggregationCycle() {
        Instant now = Instant.now(clock);

        PreviousSnapshot previous = readTxTemplate.execute(_ -> new PreviousSnapshot(
            socialRepository.findAllSignals().stream()
                .collect(Collectors.toMap(SocialSignal::assetSymbol, Function.identity(), (a, _) -> a)),
            socialRepository.findAllSourceStatuses().stream()
                .collect(Collectors.toMap(SocialSourceStatus::sourceCode, Function.identity(), (a, _) -> a))
        ));
        if (previous == null) {
            previous = new PreviousSnapshot(Map.of(), Map.of());
        }

        // Step 2: External HTTP calls strictly OUTSIDE any database transaction
        List<SocialSourceStatus> collectedStatuses = new ArrayList<>();
        Map<String, MutableSignalAccumulator> accumulators = new LinkedHashMap<>();

        for (SocialFeedProviderPort provider : feedProviders) {
            SocialFeedFetchResult result = fetchSafely(provider, now);
            SocialSourceStatus previousStatus = previous.statusesByCode().get(provider.sourceCode());
            SocialSourceStatus mergedStatus = previousStatus != null
                ? result.status().withPreservedLastSuccess(previousStatus.lastSuccessAt())
                : result.status();
            collectedStatuses.add(mergedStatus);

            for (RawAssetSocialMetrics metric : result.metrics()) {
                accumulateMetric(accumulators, provider.sourceCode(), metric, now);
            }
        }

        List<SocialSignal> unsignedSignals = new ArrayList<>(accumulators.size());
        Map<String, List<SocialInfluencer>> influencersBySymbol = new LinkedHashMap<>();

        for (MutableSignalAccumulator acc : accumulators.values()) {
            BigDecimal engagementScore = EngagementScoreCalculator.calculateEngagementScore(
                acc.mentionCount,
                acc.interactionCount,
                acc.bestTrendingRank
            );
            SocialSignal prior = previous.signalsBySymbol().get(acc.assetSymbol);
            BigDecimal deltaPct = EngagementScoreCalculator.calculateActivityDeltaPct(
                prior != null ? prior.engagementScore() : null,
                engagementScore
            );

            unsignedSignals.add(new SocialSignal(
                null,
                acc.assetSymbol,
                acc.assetName,
                1,
                acc.mentionCount,
                acc.interactionCount,
                engagementScore,
                deltaPct,
                acc.bestTrendingRank,
                List.copyOf(acc.contributingSources),
                now,
                false,
                now
            ));

            List<SocialInfluencer> topInfluencers = acc.influencersByKey.values().stream()
                .map(inf -> new SocialInfluencer(
                    null,
                    null,
                    acc.assetSymbol,
                    inf.sourceNetwork,
                    inf.profileHandle,
                    inf.displayName,
                    inf.profileUrl,
                    inf.followerCount,
                    inf.interactionTotal,
                    inf.mentionCount,
                    EngagementScoreCalculator.calculateRelevanceScore(
                        inf.followerCount,
                        inf.interactionTotal,
                        inf.mentionCount
                    ),
                    now
                ))
                .sorted(Comparator
                    .comparing(SocialInfluencer::relevanceScore, Comparator.reverseOrder())
                    .thenComparing(SocialInfluencer::interactionTotal, Comparator.reverseOrder())
                    .thenComparing(SocialInfluencer::profileHandle))
                .limit(MAX_INFLUENCERS_PER_ASSET)
                .toList();
            influencersBySymbol.put(acc.assetSymbol, topInfluencers);
        }

        List<SocialSignal> rankedSignals = EngagementScoreCalculator.assignDeterministicRanks(unsignedSignals);
        int degradedCount = (int) collectedStatuses.stream().filter(SocialSourceStatus::degraded).count();

        // Step 3: Short write transaction persisting statuses, signals/influencers (or stale preservation) + Outbox event
        SocialSourcesOverview overview = writeTxTemplate.execute(_ -> {
            socialRepository.saveAllSourceStatuses(collectedStatuses);

            int persistedRankedCount;
            boolean staleAfterCycle;
            if (!rankedSignals.isEmpty()) {
                socialRepository.replaceSignalsAndInfluencers(rankedSignals, influencersBySymbol);
                persistedRankedCount = rankedSignals.size();
                staleAfterCycle = false;
            } else {
                // Stale-while-revalidate: keep previously persisted snapshot readable and mark stale
                socialRepository.markAllSignalsStale(now);
                persistedRankedCount = socialRepository.findAllSignals().size();
                staleAfterCycle = persistedRankedCount > 0;
            }

            eventPublisher.publishEvent(new SocialCycleCompletedEvent(
                persistedRankedCount,
                degradedCount,
                now
            ));

            List<SocialSourceStatus> persistedStatuses = socialRepository.findAllSourceStatuses();
            DataFreshnessStatus overall = computeDataStatus(
                persistedStatuses,
                persistedRankedCount > 0,
                staleAfterCycle
            );
            return new SocialSourcesOverview(overall, CADENCE_MINUTES, persistedStatuses, now);
        });

        return overview != null
            ? overview
            : new SocialSourcesOverview(DataFreshnessStatus.UNAVAILABLE, CADENCE_MINUTES, collectedStatuses, now);
    }

    private SocialFeedFetchResult fetchSafely(SocialFeedProviderPort provider, Instant now) {
        try {
            return provider.fetchSnapshot(now);
        } catch (RuntimeException ex) {
            log.warn("Social feed provider {} failed unexpectedly: {}",
                textSanitizer.sanitizeForLog(provider.sourceCode()),
                textSanitizer.sanitizeForLog(ex.getMessage()));
            SocialSourceStatus fallbackStatus = new SocialSourceStatus(
                provider.sourceCode(),
                provider.displayName(),
                provider.sourceTier(),
                SocialSourceAvailabilityStatus.DEGRADED,
                true,
                "A fonte " + provider.displayName() + " falhou temporariamente neste ciclo. Últimos dados válidos preservados.",
                null,
                now,
                now.plus(Duration.ofMinutes(CADENCE_MINUTES)),
                now
            );
            return new SocialFeedFetchResult(fallbackStatus, List.of());
        }
    }

    private void accumulateMetric(
        Map<String, MutableSignalAccumulator> accumulators,
        String sourceCode,
        RawAssetSocialMetrics metric,
        Instant now
    ) {
        if (metric == null || metric.assetSymbol() == null || metric.assetSymbol().isBlank()) {
            return;
        }
        String sanitizedSymbol = textSanitizer.toStrictPlainText(metric.assetSymbol(), 24)
            .toUpperCase(Locale.ROOT);
        AssetSymbol symbol;
        try {
            symbol = AssetSymbol.of(sanitizedSymbol);
        } catch (IllegalArgumentException ex) {
            return;
        }

        String rawSanitizedName = textSanitizer.toStrictPlainText(
            metric.assetName() != null ? metric.assetName() : symbol.value(),
            120
        );
        String resolvedAssetName = rawSanitizedName.isBlank() ? symbol.value() : rawSanitizedName;

        MutableSignalAccumulator acc = accumulators.computeIfAbsent(
            symbol.value(),
            key -> new MutableSignalAccumulator(key, resolvedAssetName)
        );
        acc.mentionCount += Math.max(0, metric.mentionCount());
        acc.interactionCount += Math.max(0L, metric.interactionCount());
        acc.contributingSources.add(sourceCode);
        if (metric.trendingRank() != null && metric.trendingRank() >= 1) {
            if (acc.bestTrendingRank == null || metric.trendingRank() < acc.bestTrendingRank) {
                acc.bestTrendingRank = metric.trendingRank();
            }
        }

        for (RawInfluencerProfile rawInf : metric.influencers()) {
            accumulateInfluencer(acc, sourceCode, rawInf);
        }
    }

    private void accumulateInfluencer(
        MutableSignalAccumulator acc,
        String sourceCode,
        RawInfluencerProfile rawInf
    ) {
        if (rawInf == null || rawInf.profileHandle() == null || rawInf.profileUrl() == null) {
            return;
        }
        String cleanHandle = textSanitizer.toStrictPlainText(rawInf.profileHandle(), 120);
        if (cleanHandle.isBlank()) {
            return;
        }
        String cleanDisplay = textSanitizer.toStrictPlainText(
            rawInf.displayName() != null ? rawInf.displayName() : cleanHandle,
            160
        );
        if (cleanDisplay.isBlank()) {
            cleanDisplay = cleanHandle;
        }
        String validatedUrl;
        try {
            validatedUrl = textSanitizer.sanitizeExternalHttpsUrl(rawInf.profileUrl());
        } catch (RuntimeException ex) {
            return;
        }
        if (validatedUrl.length() > 500) {
            return;
        }

        String dedupKey = sourceCode + "::" + cleanHandle.toLowerCase(Locale.ROOT);
        MutableInfluencerAccumulator existing = acc.influencersByKey.get(dedupKey);
        if (existing == null) {
            acc.influencersByKey.put(dedupKey, new MutableInfluencerAccumulator(
                sourceCode,
                cleanHandle,
                cleanDisplay,
                validatedUrl,
                Math.max(0L, rawInf.followerCount()),
                Math.max(0L, rawInf.interactionTotal()),
                Math.max(1, rawInf.mentionCount())
            ));
        } else {
            existing.followerCount = Math.max(existing.followerCount, Math.max(0L, rawInf.followerCount()));
            existing.interactionTotal += Math.max(0L, rawInf.interactionTotal());
            existing.mentionCount += Math.max(1, rawInf.mentionCount());
        }
    }

    private QuotePairResolution resolveCryptoNavigation(String symbol, CurrencyCode preferredCurrency) {
        return currencyPreferencePort.resolveQuotePair(
            AssetSymbol.of(symbol),
            MarketType.CRYPTO,
            preferredCurrency
        );
    }

    private AssetSymbol parseAssetSymbol(String rawSymbol) {
        if (rawSymbol == null || rawSymbol.isBlank()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Símbolo Inválido",
                "Informe um símbolo de criptoativo válido (1 a 24 caracteres alfanuméricos)."
            );
        }
        try {
            return AssetSymbol.of(rawSymbol);
        } catch (IllegalArgumentException ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Símbolo Inválido",
                "O símbolo informado não atende ao formato permitido: " + textSanitizer.toStrictPlainText(rawSymbol, 32)
            );
        }
    }

    private String normalizeQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return null;
        }
        String sanitized = textSanitizer.toStrictPlainText(rawQuery, 60);
        return sanitized.isBlank() ? null : sanitized;
    }

    private Instant resolveAsOf(List<SocialSignal> signals, List<SocialSourceStatus> statuses) {
        Instant latest = null;
        for (SocialSignal signal : signals) {
            if (latest == null || signal.snapshotAt().isAfter(latest)) {
                latest = signal.snapshotAt();
            }
        }
        if (latest != null) {
            return latest;
        }
        for (SocialSourceStatus status : statuses) {
            if (status.lastSuccessAt() != null && (latest == null || status.lastSuccessAt().isAfter(latest))) {
                latest = status.lastSuccessAt();
            }
        }
        return latest != null ? latest : Instant.now(clock);
    }

    private boolean hasOperationalSource(List<SocialSourceStatus> statuses) {
        return statuses.stream()
            .anyMatch(s -> s.availabilityStatus() == SocialSourceAvailabilityStatus.OPERATIONAL);
    }

    private DataFreshnessStatus computeDataStatus(
        List<SocialSourceStatus> statuses,
        boolean hasSignals,
        boolean stale
    ) {
        boolean anyOperational = hasOperationalSource(statuses);
        boolean anyDegraded = statuses.stream().anyMatch(SocialSourceStatus::degraded);
        if (anyOperational) {
            if (stale) {
                return DataFreshnessStatus.STALE;
            }
            return anyDegraded ? DataFreshnessStatus.PARTIAL : DataFreshnessStatus.FRESH;
        }
        return hasSignals ? DataFreshnessStatus.STALE : DataFreshnessStatus.UNAVAILABLE;
    }

    private record PreviousSnapshot(
        Map<String, SocialSignal> signalsBySymbol,
        Map<String, SocialSourceStatus> statusesByCode
    ) {}

    private static final class MutableSignalAccumulator {
        final String assetSymbol;
        final String assetName;
        int mentionCount;
        long interactionCount;
        Integer bestTrendingRank;
        final Set<String> contributingSources = new LinkedHashSet<>();
        final Map<String, MutableInfluencerAccumulator> influencersByKey = new LinkedHashMap<>();

        MutableSignalAccumulator(String assetSymbol, String assetName) {
            this.assetSymbol = assetSymbol;
            this.assetName = assetName;
        }
    }

    private static final class MutableInfluencerAccumulator {
        final String sourceNetwork;
        final String profileHandle;
        final String displayName;
        final String profileUrl;
        long followerCount;
        long interactionTotal;
        int mentionCount;

        MutableInfluencerAccumulator(
            String sourceNetwork,
            String profileHandle,
            String displayName,
            String profileUrl,
            long followerCount,
            long interactionTotal,
            int mentionCount
        ) {
            this.sourceNetwork = sourceNetwork;
            this.profileHandle = profileHandle;
            this.displayName = displayName;
            this.profileUrl = profileUrl;
            this.followerCount = followerCount;
            this.interactionTotal = interactionTotal;
            this.mentionCount = mentionCount;
        }
    }
}
