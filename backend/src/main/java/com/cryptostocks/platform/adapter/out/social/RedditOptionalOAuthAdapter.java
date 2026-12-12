package com.cryptostocks.platform.adapter.out.social;

import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Optional Reddit OAuth2 adapter.
 * Disabled by default when REDDIT_CLIENT_ID / REDDIT_CLIENT_SECRET are not configured,
 * ensuring zero impact on the free public social aggregation cycle.
 */
@Component
public class RedditOptionalOAuthAdapter implements SocialFeedProviderPort {

    public static final String SOURCE_CODE = "REDDIT_OAUTH";
    private static final String DISPLAY_NAME = "Reddit (OAuth2)";
    private static final String DISABLED_NOTICE =
        "Integração opcional Reddit desativada por padrão (sem credenciais OAuth2 configuradas).";
    private static final String CONFIGURED_NOTICE =
        "Credenciais OAuth2 do Reddit detectadas; coleta opcional aguardando habilitação do host na allowlist.";

    private final String clientId;
    private final String clientSecret;

    public RedditOptionalOAuthAdapter(
        @Value("${app.external.reddit-client-id:}") String clientId,
        @Value("${app.external.reddit-client-secret:}") String clientSecret
    ) {
        this.clientId = clientId == null ? "" : clientId.trim();
        this.clientSecret = clientSecret == null ? "" : clientSecret.trim();
    }

    @Override
    public String sourceCode() {
        return SOURCE_CODE;
    }

    @Override
    public String displayName() {
        return DISPLAY_NAME;
    }

    @Override
    public SocialSourceTier sourceTier() {
        return SocialSourceTier.OPTIONAL_FREE_AUTH;
    }

    public boolean isEnabled() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    @Override
    public SocialFeedFetchResult fetchSnapshot(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!isEnabled()) {
            SocialSourceStatus status = new SocialSourceStatus(
                SOURCE_CODE,
                DISPLAY_NAME,
                SocialSourceTier.OPTIONAL_FREE_AUTH,
                SocialSourceAvailabilityStatus.DISABLED,
                false,
                DISABLED_NOTICE,
                null,
                now,
                null,
                now
            );
            return new SocialFeedFetchResult(status, List.of());
        }

        SocialSourceStatus degraded = new SocialSourceStatus(
            SOURCE_CODE,
            DISPLAY_NAME,
            SocialSourceTier.OPTIONAL_FREE_AUTH,
            SocialSourceAvailabilityStatus.DEGRADED,
            true,
            CONFIGURED_NOTICE,
            null,
            now,
            now.plus(Duration.ofMinutes(30)),
            now
        );
        return new SocialFeedFetchResult(degraded, List.of());
    }
}
