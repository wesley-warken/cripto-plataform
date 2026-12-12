package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface FxRatePort {

    FxRateSnapshot getLatestRate(CurrencyCode baseCurrency, CurrencyCode quoteCurrency);

    Optional<FxRateSnapshot> getHistoricalRate(
        CurrencyCode baseCurrency,
        CurrencyCode quoteCurrency,
        LocalDate referenceDate
    );

    record FxRateSnapshot(
        CurrencyCode baseCurrency,
        CurrencyCode quoteCurrency,
        BigDecimal rate,
        BigDecimal dailyChangePct,
        String sourceProvider,
        Instant asOf,
        boolean stale
    ) {}
}
