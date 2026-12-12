package com.cryptostocks.platform.application.service;

import com.cryptostocks.platform.api.PlatformPreferenceApi;
import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase;
import com.cryptostocks.platform.application.port.out.GlobalPreferenceRepositoryPort;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.platform.domain.preference.QuotePairPolicy;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.QuotePairResolution;
import com.cryptostocks.shared.event.PreferencesUpdatedEvent;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.OwnerContextPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Primary CurrencyPreferencePort implementation via DIP (platform implements shared port),
 * plus ManagePreferencesUseCase and PlatformPreferenceApi.
 */
@Service
@Primary
public class GlobalPreferenceService
    implements ManagePreferencesUseCase, PlatformPreferenceApi, CurrencyPreferencePort {

    private final GlobalPreferenceRepositoryPort repositoryPort;
    private final OwnerContextPort ownerContextPort;
    private final AssetDirectoryPort assetDirectoryPort;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final QuotePairPolicy quotePairPolicy;

    public GlobalPreferenceService(
        GlobalPreferenceRepositoryPort repositoryPort,
        OwnerContextPort ownerContextPort,
        AssetDirectoryPort assetDirectoryPort,
        ApplicationEventPublisher eventPublisher,
        Clock clock
    ) {
        this.repositoryPort = repositoryPort;
        this.ownerContextPort = ownerContextPort;
        this.assetDirectoryPort = assetDirectoryPort;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.quotePairPolicy = new QuotePairPolicy();
    }

    @Override
    @Transactional
    public GlobalPreference getCurrentPreferences() {
        OwnerId ownerId = ownerContextPort.currentOwner();
        return repositoryPort.findByOwnerId(ownerId)
            .orElseGet(() -> repositoryPort.save(GlobalPreference.defaultFor(ownerId, Instant.now(clock))));
    }

    @Override
    @Transactional
    public GlobalPreference updateCurrentPreferences(UpdatePreferencesCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        OwnerId ownerId = ownerContextPort.currentOwner();
        Instant now = Instant.now(clock);

        GlobalPreference existing = repositoryPort.findByOwnerId(ownerId)
            .orElseGet(() -> GlobalPreference.defaultFor(ownerId, now));
        CurrencyCode previousCurrency = existing.preferredCurrency();

        GlobalPreference updated = existing.update(
            command.preferredCurrency(),
            command.lastActiveModule(),
            command.displayTimezone(),
            now
        );

        GlobalPreference saved = repositoryPort.save(updated);

        eventPublisher.publishEvent(new PreferencesUpdatedEvent(
            ownerId,
            previousCurrency,
            saved.preferredCurrency(),
            saved.lastActiveModule(),
            now
        ));

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public GlobalPreferenceView getGlobalPreferences(OwnerId ownerId) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        GlobalPreference pref = repositoryPort.findByOwnerId(ownerId)
            .orElseGet(() -> GlobalPreference.defaultFor(ownerId, Instant.now(clock)));
        return new GlobalPreferenceView(
            pref.preferredCurrency(),
            pref.lastActiveModule(),
            pref.displayTimezone(),
            pref.updatedAt()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CurrencyCode currentPreferredCurrency() {
        OwnerId ownerId = ownerContextPort.currentOwner();
        return repositoryPort.findByOwnerId(ownerId)
            .map(GlobalPreference::preferredCurrency)
            .orElse(GlobalPreference.DEFAULT_CURRENCY);
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId currentDisplayZoneId() {
        OwnerId ownerId = ownerContextPort.currentOwner();
        return repositoryPort.findByOwnerId(ownerId)
            .map(GlobalPreference::displayZoneId)
            .orElseGet(() -> ZoneId.of(GlobalPreference.DEFAULT_TIMEZONE));
    }

    @Override
    @Transactional
    public void updatePreferredCurrency(CurrencyCode currency) {
        Objects.requireNonNull(currency, "currency must not be null");
        updateCurrentPreferences(new UpdatePreferencesCommand(currency, null, null));
    }

    @Override
    @Transactional(readOnly = true)
    public QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType) {
        return resolveQuotePair(symbol, marketType, currentPreferredCurrency());
    }

    @Override
    @Transactional(readOnly = true)
    public QuotePairResolution resolveQuotePair(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency
    ) {
        Set<CurrencyCode> availableQuotes = assetDirectoryPort.findBySymbolAndMarket(symbol, marketType)
            .map(AssetDirectoryPort.AssetDescriptor::availableQuoteCurrencies)
            .orElse(Set.of());
        return quotePairPolicy.resolve(symbol, marketType, requestedCurrency, availableQuotes);
    }
}
