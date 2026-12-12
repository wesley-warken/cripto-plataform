package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.domain.CurrencyCode;

public interface ManagePreferencesUseCase {

    GlobalPreference getCurrentPreferences();

    GlobalPreference updateCurrentPreferences(UpdatePreferencesCommand command);

    record UpdatePreferencesCommand(
        CurrencyCode preferredCurrency,
        String lastActiveModule,
        String displayTimezone
    ) {}
}
