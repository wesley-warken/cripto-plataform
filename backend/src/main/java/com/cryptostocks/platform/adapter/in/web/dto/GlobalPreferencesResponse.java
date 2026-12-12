package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.domain.CurrencyCode;
import java.time.Instant;

public record GlobalPreferencesResponse(
    CurrencyCode preferredCurrency,
    String lastActiveModule,
    String displayTimezone,
    Instant updatedAt
) {
    public static GlobalPreferencesResponse from(GlobalPreference pref) {
        return new GlobalPreferencesResponse(
            pref.preferredCurrency(),
            pref.lastActiveModule(),
            pref.displayTimezone(),
            pref.updatedAt()
        );
    }
}
