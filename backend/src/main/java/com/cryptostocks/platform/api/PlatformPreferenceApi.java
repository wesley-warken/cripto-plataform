package com.cryptostocks.platform.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;

public interface PlatformPreferenceApi {

    GlobalPreferenceView getGlobalPreferences(OwnerId ownerId);

    record GlobalPreferenceView(
        CurrencyCode preferredCurrency,
        String lastActiveModule,
        String displayTimezone,
        Instant updatedAt
    ) {}
}
