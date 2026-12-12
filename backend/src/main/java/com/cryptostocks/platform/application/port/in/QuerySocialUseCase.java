package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.domain.social.SocialInfluencer;
import com.cryptostocks.platform.domain.social.SocialSignal;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public interface QuerySocialUseCase {

    SocialRankingView listRanking(
        String query,
        String sortProperty,
        boolean ascending,
        int page,
        int size
    );

    SocialAssetDetailView getAssetDetail(String symbol);

    SocialSourcesOverview getSourcesStatus();

    SocialSourcesOverview refreshSources();

    record SocialSignalWithNavigation(
        SocialSignal signal,
        QuotePairResolution quoteNavigation
    ) {
        public SocialSignalWithNavigation {
            Objects.requireNonNull(signal, "signal must not be null");
            Objects.requireNonNull(quoteNavigation, "quoteNavigation must not be null");
        }
    }

    record SocialRankingView(
        PageResult<SocialSignalWithNavigation> pageResult,
        List<SocialSourceStatus> sourceStatuses,
        String nonAdvisoryNotice
    ) {
        public SocialRankingView {
            Objects.requireNonNull(pageResult, "pageResult must not be null");
            sourceStatuses = sourceStatuses == null ? List.of() : List.copyOf(sourceStatuses);
            Objects.requireNonNull(nonAdvisoryNotice, "nonAdvisoryNotice must not be null");
        }
    }

    record SocialAssetDetailView(
        SocialSignalWithNavigation signal,
        List<SocialInfluencer> influencers,
        List<SocialSourceStatus> sourceStatuses,
        String nonAdvisoryNotice
    ) {
        public SocialAssetDetailView {
            Objects.requireNonNull(signal, "signal must not be null");
            influencers = influencers == null ? List.of() : List.copyOf(influencers);
            sourceStatuses = sourceStatuses == null ? List.of() : List.copyOf(sourceStatuses);
            Objects.requireNonNull(nonAdvisoryNotice, "nonAdvisoryNotice must not be null");
        }
    }

    record SocialSourcesOverview(
        DataFreshnessStatus overallStatus,
        int cadenceMinutes,
        List<SocialSourceStatus> sources,
        Instant evaluatedAt
    ) {
        public SocialSourcesOverview {
            Objects.requireNonNull(overallStatus, "overallStatus must not be null");
            sources = sources == null ? List.of() : List.copyOf(sources);
            Objects.requireNonNull(evaluatedAt, "evaluatedAt must not be null");
        }
    }
}
