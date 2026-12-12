package com.cryptostocks.platform.adapter.in.scheduler;

import com.cryptostocks.platform.application.service.SocialAggregationService;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Consolidated 30-minute social intelligence scheduler.
 * Triggers Bluesky Public AppView (30 min), CoinGecko Trending (60 min cached inside adapter),
 * optional Reddit OAuth2 (DISABLED by default), and explicit X/Twitter degradation status.
 */
@Component
public class SocialRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(SocialRefreshScheduler.class);

    private final SocialAggregationService socialAggregationService;

    public SocialRefreshScheduler(SocialAggregationService socialAggregationService) {
        this.socialAggregationService = Objects.requireNonNull(
            socialAggregationService,
            "socialAggregationService must not be null"
        );
    }

    @Scheduled(
        fixedDelayString = "${app.social.refresh-interval-ms:1800000}",
        initialDelayString = "${app.social.initial-delay-ms:60000}"
    )
    public void refreshSocialIntelligence() {
        try {
            var overview = socialAggregationService.runAggregationCycle();
            log.info("Social refresh cycle finished with overallStatus={} sources={}",
                overview.overallStatus(), overview.sources().size());
        } catch (RuntimeException ex) {
            log.warn("Scheduled social refresh cycle encountered an error: {}", ex.getMessage());
        }
    }
}
