package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.domain.social.SocialInfluencer;
import com.cryptostocks.platform.domain.social.SocialSignal;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface SocialRepositoryPort {

    List<SocialSourceStatus> findAllSourceStatuses();

    Optional<SocialSourceStatus> findSourceStatus(String sourceCode);

    void saveAllSourceStatuses(List<SocialSourceStatus> statuses);

    List<SocialSignal> findAllSignals();

    Optional<SocialSignal> findSignalBySymbol(String assetSymbol);

    SocialSignalPageSlice findSignals(
        String normalizedQuery,
        String sortProperty,
        boolean ascending,
        int page,
        int size
    );

    List<SocialInfluencer> findInfluencersBySymbol(String assetSymbol);

    void replaceSignalsAndInfluencers(
        List<SocialSignal> rankedSignals,
        Map<String, List<SocialInfluencer>> influencersBySymbol
    );

    void markAllSignalsStale(Instant updatedAt);

    record SocialSignalPageSlice(
        List<SocialSignal> items,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
        public SocialSignalPageSlice {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }
}
