package com.cryptostocks.platform.domain.preference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuotePairPolicyTest {

    private final QuotePairPolicy policy = new QuotePairPolicy();

    @Test
    @DisplayName("Default USD guarantees 0% accidental BRL redirect for crypto and US stocks (e.g. POPCAT, NVDA)")
    void shouldAlwaysResolveUsdWithoutBrlRedirectWhenPreferenceIsUsd() {
        QuotePairResolution popcat = policy.resolve(
            AssetSymbol.of("POPCAT"),
            MarketType.CRYPTO,
            CurrencyCode.USD,
            Set.of(CurrencyCode.USD)
        );
        assertThat(popcat.requestedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(popcat.resolvedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(popcat.pairLabel()).isEqualTo("POPCAT/USD");
        assertThat(popcat.fallbackToUsdApplied()).isFalse();
        assertThat(popcat.noticePtBr()).isNull();

        // Even if an asset supports BRL, USD preference MUST remain strictly USD
        QuotePairResolution btc = policy.resolve(
            AssetSymbol.of("BTC"),
            MarketType.CRYPTO,
            CurrencyCode.USD,
            Set.of(CurrencyCode.USD, CurrencyCode.BRL, CurrencyCode.EUR)
        );
        assertThat(btc.resolvedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(btc.pairLabel()).isEqualTo("BTC/USD");
        assertThat(btc.fallbackToUsdApplied()).isFalse();

        // Null requested currency defaults safely to USD
        QuotePairResolution nvda = policy.resolve(
            AssetSymbol.of("NVDA"),
            MarketType.US_STOCK,
            null,
            Set.of(CurrencyCode.USD)
        );
        assertThat(nvda.resolvedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(nvda.pairLabel()).isEqualTo("NVDA/USD");
    }

    @Test
    @DisplayName("Explicit BRL preference uses compatible pair when asset supports BRL (BTC/BRL, PETR4/BRL)")
    void shouldUseCompatiblePairWhenExplicitlyConfiguredAndSupported() {
        QuotePairResolution btcBrl = policy.resolve(
            AssetSymbol.of("BTC"),
            MarketType.CRYPTO,
            CurrencyCode.BRL,
            Set.of(CurrencyCode.USD, CurrencyCode.BRL, CurrencyCode.EUR)
        );
        assertThat(btcBrl.resolvedCurrency()).isEqualTo(CurrencyCode.BRL);
        assertThat(btcBrl.pairLabel()).isEqualTo("BTC/BRL");
        assertThat(btcBrl.fallbackToUsdApplied()).isFalse();
        assertThat(btcBrl.noticePtBr()).isNull();

        QuotePairResolution petr4Brl = policy.resolve(
            AssetSymbol.of("PETR4"),
            MarketType.B3_STOCK,
            CurrencyCode.BRL,
            Set.of(CurrencyCode.BRL)
        );
        assertThat(petr4Brl.resolvedCurrency()).isEqualTo(CurrencyCode.BRL);
        assertThat(petr4Brl.pairLabel()).isEqualTo("PETR4/BRL");
        assertThat(petr4Brl.fallbackToUsdApplied()).isFalse();
        assertThat(petr4Brl.noticePtBr()).isNull();
    }

    @Test
    @DisplayName("Unsupported BRL/EUR pair falls back deterministically to USD with explicit PT-BR notice")
    void shouldFallbackToUsdWithExplicitNoticeWhenRequestedPairUnavailable() {
        QuotePairResolution popcatBrl = policy.resolve(
            AssetSymbol.of("POPCAT"),
            MarketType.CRYPTO,
            CurrencyCode.BRL,
            Set.of(CurrencyCode.USD)
        );
        assertThat(popcatBrl.requestedCurrency()).isEqualTo(CurrencyCode.BRL);
        assertThat(popcatBrl.resolvedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(popcatBrl.pairLabel()).isEqualTo("POPCAT/USD");
        assertThat(popcatBrl.fallbackToUsdApplied()).isTrue();
        assertThat(popcatBrl.noticePtBr()).contains("BRL", "POPCAT", "USD");

        QuotePairResolution nvdaEur = policy.resolve(
            AssetSymbol.of("NVDA"),
            MarketType.US_STOCK,
            CurrencyCode.EUR,
            Set.of(CurrencyCode.USD)
        );
        assertThat(nvdaEur.resolvedCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(nvdaEur.fallbackToUsdApplied()).isTrue();
        assertThat(nvdaEur.noticePtBr()).contains("EUR", "NVDA", "USD");
    }

    @Test
    @DisplayName("GlobalPreference defaults to USD/PORTFOLIO and rejects unknown IANA timezones")
    void shouldEnforceGlobalPreferenceDefaultsAndTimezoneValidation() {
        Instant now = Instant.parse("2026-11-26T20:00:00Z");
        GlobalPreference pref = GlobalPreference.defaultFor(OwnerId.DEFAULT_INSTANCE_OWNER, now);
        assertThat(pref.preferredCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(pref.lastActiveModule()).isEqualTo("PORTFOLIO");
        assertThat(pref.displayTimezone()).isEqualTo("America/Sao_Paulo");

        GlobalPreference updated = pref.update(CurrencyCode.EUR, "SOCIAL", "UTC", now.plusSeconds(60));
        assertThat(updated.preferredCurrency()).isEqualTo(CurrencyCode.EUR);
        assertThat(updated.lastActiveModule()).isEqualTo("SOCIAL");
        assertThat(updated.displayTimezone()).isEqualTo("UTC");

        assertThatThrownBy(() -> pref.update(CurrencyCode.USD, "PORTFOLIO", "Mars/Olympus", now))
            .isInstanceOf(PlatformException.class)
            .extracting(e -> ((PlatformException) e).httpStatus())
            .isEqualTo(422);
    }
}
