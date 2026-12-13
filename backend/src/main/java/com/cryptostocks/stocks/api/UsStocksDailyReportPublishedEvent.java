package com.cryptostocks.stocks.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record UsStocksDailyReportPublishedEvent(
    UUID reportId,
    LocalDate tradingDate,
    String editionType,
    String generationSource,
    Instant generatedAtUtc
) {
}
