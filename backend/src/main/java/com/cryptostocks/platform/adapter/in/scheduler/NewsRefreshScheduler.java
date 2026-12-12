package com.cryptostocks.platform.adapter.in.scheduler;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsRefreshOutcome;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 30-minute consolidated scheduler refreshing the unified macro & crypto market news hub.
 */
@Component
@ConditionalOnProperty(name = "app.news.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class NewsRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(NewsRefreshScheduler.class);

    private final QueryNewsUseCase queryNewsUseCase;
    private final TextSanitizerPort textSanitizer;

    public NewsRefreshScheduler(
        QueryNewsUseCase queryNewsUseCase,
        TextSanitizerPort textSanitizer
    ) {
        this.queryNewsUseCase = Objects.requireNonNull(queryNewsUseCase, "queryNewsUseCase must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
    }

    @Scheduled(
        fixedDelayString = "${app.news.refresh-interval-ms:1800000}",
        initialDelayString = "${app.news.initial-delay-ms:60000}"
    )
    public void scheduledNewsRefresh() {
        try {
            NewsRefreshOutcome outcome = queryNewsUseCase.refreshNews();
            log.info(
                "Scheduled market news refresh completed refreshed={} newlyIngested={} stale={}",
                outcome.refreshed(),
                outcome.newlyIngestedCount(),
                outcome.stale()
            );
        } catch (RuntimeException ex) {
            log.warn("Scheduled market news refresh failed: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
        }
    }
}
