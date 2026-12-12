package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.application.port.out.SocialRepositoryPort;
import com.cryptostocks.platform.domain.social.SocialInfluencer;
import com.cryptostocks.platform.domain.social.SocialSignal;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
public class SocialPersistenceAdapter implements SocialRepositoryPort {

    private final SocialSourceStatusJpaRepository sourceStatusRepository;
    private final SocialSignalJpaRepository signalRepository;
    private final SocialInfluencerJpaRepository influencerRepository;

    public SocialPersistenceAdapter(
        SocialSourceStatusJpaRepository sourceStatusRepository,
        SocialSignalJpaRepository signalRepository,
        SocialInfluencerJpaRepository influencerRepository
    ) {
        this.sourceStatusRepository = Objects.requireNonNull(sourceStatusRepository);
        this.signalRepository = Objects.requireNonNull(signalRepository);
        this.influencerRepository = Objects.requireNonNull(influencerRepository);
    }

    @Override
    public List<SocialSourceStatus> findAllSourceStatuses() {
        return sourceStatusRepository.findAllByOrderBySourceCodeAsc().stream()
            .map(this::toDomainStatus)
            .toList();
    }

    @Override
    public Optional<SocialSourceStatus> findSourceStatus(String sourceCode) {
        return sourceStatusRepository.findById(sourceCode).map(this::toDomainStatus);
    }

    @Override
    public void saveAllSourceStatuses(List<SocialSourceStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return;
        }
        List<SocialSourceStatusJpaEntity> toSave = new ArrayList<>(statuses.size());
        for (SocialSourceStatus status : statuses) {
            SocialSourceStatusJpaEntity entity = sourceStatusRepository.findById(status.sourceCode())
                .map(existing -> {
                    existing.updateFrom(
                        status.displayName(),
                        status.sourceTier(),
                        status.availabilityStatus(),
                        status.degraded(),
                        status.userNoticePtBr(),
                        status.lastSuccessAt(),
                        status.lastAttemptAt(),
                        status.nextRetryAt(),
                        status.updatedAt()
                    );
                    return existing;
                })
                .orElseGet(() -> new SocialSourceStatusJpaEntity(
                    status.sourceCode(),
                    status.displayName(),
                    status.sourceTier(),
                    status.availabilityStatus(),
                    status.degraded(),
                    status.userNoticePtBr(),
                    status.lastSuccessAt(),
                    status.lastAttemptAt(),
                    status.nextRetryAt(),
                    status.updatedAt()
                ));
            toSave.add(entity);
        }
        sourceStatusRepository.saveAll(toSave);
    }

    @Override
    public List<SocialSignal> findAllSignals() {
        return signalRepository.findAllByOrderByRankPositionAsc().stream()
            .map(this::toDomainSignal)
            .toList();
    }

    @Override
    public Optional<SocialSignal> findSignalBySymbol(String assetSymbol) {
        return signalRepository.findByAssetSymbolIgnoreCase(assetSymbol).map(this::toDomainSignal);
    }

    @Override
    public SocialSignalPageSlice findSignals(
        String normalizedQuery,
        String sortProperty,
        boolean ascending,
        int page,
        int size
    ) {
        Sort.Order primaryOrder = ascending
            ? Sort.Order.asc(sortProperty).nullsLast()
            : Sort.Order.desc(sortProperty).nullsLast();
        Sort sort = "rankPosition".equals(sortProperty)
            ? Sort.by(primaryOrder)
            : Sort.by(primaryOrder, Sort.Order.asc("rankPosition"));
        Pageable pageable = PageRequest.of(page, size, sort);

        Page<SocialSignalJpaEntity> resultPage = (normalizedQuery == null || normalizedQuery.isBlank())
            ? signalRepository.findAll(pageable)
            : signalRepository.searchByQuery(normalizedQuery, pageable);

        List<SocialSignal> items = resultPage.getContent().stream()
            .map(this::toDomainSignal)
            .toList();

        return new SocialSignalPageSlice(
            items,
            resultPage.getNumber(),
            resultPage.getSize(),
            resultPage.getTotalElements(),
            resultPage.getTotalPages()
        );
    }

    @Override
    public List<SocialInfluencer> findInfluencersBySymbol(String assetSymbol) {
        return influencerRepository.findAllByAssetSymbolIgnoreCaseOrderByRelevanceScoreDesc(assetSymbol).stream()
            .map(this::toDomainInfluencer)
            .toList();
    }

    @Override
    public void replaceSignalsAndInfluencers(
        List<SocialSignal> rankedSignals,
        Map<String, List<SocialInfluencer>> influencersBySymbol
    ) {
        if (rankedSignals == null || rankedSignals.isEmpty()) {
            return;
        }

        Map<String, SocialSignalJpaEntity> existingBySymbol = new LinkedHashMap<>();
        for (SocialSignalJpaEntity existing : signalRepository.findAll()) {
            existingBySymbol.put(existing.getAssetSymbol(), existing);
        }

        Set<String> incomingSymbols = new LinkedHashSet<>();
        for (SocialSignal signal : rankedSignals) {
            incomingSymbols.add(signal.assetSymbol());
        }

        List<SocialSignalJpaEntity> obsolete = existingBySymbol.values().stream()
            .filter(e -> !incomingSymbols.contains(e.getAssetSymbol()))
            .toList();
        if (!obsolete.isEmpty()) {
            signalRepository.deleteAll(obsolete);
            signalRepository.flush();
        }

        for (SocialSignal signal : rankedSignals) {
            String[] sourcesArray = signal.contributingSources().toArray(String[]::new);
            SocialSignalJpaEntity entity = existingBySymbol.get(signal.assetSymbol());
            if (entity == null) {
                entity = new SocialSignalJpaEntity(
                    signal.assetSymbol(),
                    signal.assetName(),
                    signal.rankPosition(),
                    signal.mentionCount(),
                    signal.interactionCount(),
                    signal.engagementScore(),
                    signal.activityDeltaPct(),
                    signal.trendingRank(),
                    sourcesArray,
                    signal.snapshotAt(),
                    signal.stale(),
                    signal.updatedAt()
                );
            } else {
                entity.updateFrom(
                    signal.assetName(),
                    signal.rankPosition(),
                    signal.mentionCount(),
                    signal.interactionCount(),
                    signal.engagementScore(),
                    signal.activityDeltaPct(),
                    signal.trendingRank(),
                    sourcesArray,
                    signal.snapshotAt(),
                    signal.stale(),
                    signal.updatedAt()
                );
            }

            SocialSignalJpaEntity saved = signalRepository.saveAndFlush(entity);

            influencerRepository.deleteAllBySignalId(saved.getId());
            influencerRepository.flush();

            List<SocialInfluencer> influencers = influencersBySymbol != null
                ? influencersBySymbol.getOrDefault(signal.assetSymbol(), List.of())
                : List.of();
            if (!influencers.isEmpty()) {
                List<SocialInfluencerJpaEntity> influencerEntities = influencers.stream()
                    .map(inf -> new SocialInfluencerJpaEntity(
                        saved.getId(),
                        saved.getAssetSymbol(),
                        inf.sourceNetwork(),
                        inf.profileHandle(),
                        inf.displayName(),
                        inf.profileUrl(),
                        inf.followerCount(),
                        inf.interactionTotal(),
                        inf.mentionCount(),
                        inf.relevanceScore(),
                        inf.capturedAt()
                    ))
                    .toList();
                influencerRepository.saveAll(influencerEntities);
            }
        }
    }

    @Override
    public void markAllSignalsStale(Instant updatedAt) {
        List<SocialSignalJpaEntity> all = signalRepository.findAll();
        if (all.isEmpty()) {
            return;
        }
        for (SocialSignalJpaEntity entity : all) {
            entity.markStale(updatedAt);
        }
        signalRepository.saveAll(all);
    }

    private SocialSourceStatus toDomainStatus(SocialSourceStatusJpaEntity entity) {
        return new SocialSourceStatus(
            entity.getSourceCode(),
            entity.getDisplayName(),
            entity.getSourceTier(),
            entity.getAvailabilityStatus(),
            entity.isDegraded(),
            entity.getUserNoticePtBr(),
            entity.getLastSuccessAt(),
            entity.getLastAttemptAt(),
            entity.getNextRetryAt(),
            entity.getUpdatedAt()
        );
    }

    private SocialSignal toDomainSignal(SocialSignalJpaEntity entity) {
        List<String> sources = entity.getContributingSources() == null
            ? List.of()
            : Arrays.asList(entity.getContributingSources());
        return new SocialSignal(
            entity.getId(),
            entity.getAssetSymbol(),
            entity.getAssetName(),
            entity.getRankPosition(),
            entity.getMentionCount(),
            entity.getInteractionCount(),
            entity.getEngagementScore(),
            entity.getActivityDeltaPct(),
            entity.getTrendingRank(),
            sources,
            entity.getSnapshotAt(),
            entity.isStale(),
            entity.getUpdatedAt()
        );
    }

    private SocialInfluencer toDomainInfluencer(SocialInfluencerJpaEntity entity) {
        return new SocialInfluencer(
            entity.getId(),
            entity.getSignalId(),
            entity.getAssetSymbol(),
            entity.getSourceNetwork(),
            entity.getProfileHandle(),
            entity.getDisplayName(),
            entity.getProfileUrl(),
            entity.getFollowerCount(),
            entity.getInteractionTotal(),
            entity.getMentionCount(),
            entity.getRelevanceScore(),
            entity.getCapturedAt()
        );
    }
}
