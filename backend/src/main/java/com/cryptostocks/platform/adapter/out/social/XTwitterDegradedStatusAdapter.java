package com.cryptostocks.platform.adapter.out.social;

import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Explicit graceful degradation adapter for X / Twitter.
 * Models UNAVAILABLE_PAID_ONLY or UNAVAILABLE_REGIONAL isolation without breaking
 * Bluesky Public or CoinGecko Trending rankings.
 */
@Component
public class XTwitterDegradedStatusAdapter implements SocialFeedProviderPort {

    public static final String SOURCE_CODE = "X_TWITTER";
    private static final String DISPLAY_NAME = "X / Twitter";
    private static final String PAID_ONLY_NOTICE =
        "A fonte X / Twitter está temporariamente indisponível devido a restrições regionais ou exigência de acesso pago da API externa. O ranking abaixo segue operando com as fontes públicas gratuitas ativas.";
    private static final String REGIONAL_NOTICE =
        "A fonte X / Twitter está temporariamente indisponível nesta região devido a restrições de acesso externo. O ranking abaixo segue operando normalmente com Bluesky e CoinGecko Trending.";

    private final SocialSourceAvailabilityStatus configuredStatus;

    public XTwitterDegradedStatusAdapter(
        @Value("${app.social.x-twitter.status:UNAVAILABLE_PAID_ONLY}") String configuredStatus
    ) {
        this.configuredStatus = parseSupportedStatus(configuredStatus);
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
        return SocialSourceTier.RESTRICTED_OR_PAID;
    }

    @Override
    public SocialFeedFetchResult fetchSnapshot(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        String notice = configuredStatus == SocialSourceAvailabilityStatus.UNAVAILABLE_REGIONAL
            ? REGIONAL_NOTICE
            : PAID_ONLY_NOTICE;

        SocialSourceStatus status = new SocialSourceStatus(
            SOURCE_CODE,
            DISPLAY_NAME,
            SocialSourceTier.RESTRICTED_OR_PAID,
            configuredStatus,
            true,
            notice,
            null,
            now,
            now.plus(Duration.ofMinutes(30)),
            now
        );
        return new SocialFeedFetchResult(status, List.of());
    }

    private static SocialSourceAvailabilityStatus parseSupportedStatus(String raw) {
        if (raw != null && "UNAVAILABLE_REGIONAL".equalsIgnoreCase(raw.trim().toUpperCase(Locale.ROOT))) {
            return SocialSourceAvailabilityStatus.UNAVAILABLE_REGIONAL;
        }
        return SocialSourceAvailabilityStatus.UNAVAILABLE_PAID_ONLY;
    }
}
