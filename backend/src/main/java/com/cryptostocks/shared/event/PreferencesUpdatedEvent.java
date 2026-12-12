package com.cryptostocks.shared.event;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;

public record PreferencesUpdatedEvent(
    OwnerId ownerId,
    CurrencyCode previousCurrency,
    CurrencyCode newCurrency,
    String lastActiveModule,
    Instant occurredAt
) {}
