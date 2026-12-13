package com.cryptostocks.stocks.domain.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

public record StockInstrument(
    String ticker,
    String companyName,
    String cik,
    String exchange,
    StocksEnums.SectorCode sectorCode,
    String sectorNamePt,
    String industryName,
    LocalDate ipoDate,
    boolean top200,
    Integer marketCapRank,
    boolean active,
    Instant lastOnDemandRequestedAt,
    Instant createdAt,
    Instant updatedAt
) {
    public StockInstrument {
        Objects.requireNonNull(ticker, "ticker must not be null");
        ticker = ticker.trim().toUpperCase(Locale.ROOT);
        if (!StocksConstants.TICKER_PATTERN.matcher(ticker).matches()) {
            throw StocksDomainException.validationError("Ticker inválido: " + ticker);
        }
        Objects.requireNonNull(companyName, "companyName must not be null");
        Objects.requireNonNull(exchange, "exchange must not be null");
        Objects.requireNonNull(sectorCode, "sectorCode must not be null");
        sectorNamePt = (sectorNamePt == null || sectorNamePt.isBlank()) ? sectorCode.displayNamePt() : sectorNamePt;
        if (marketCapRank != null && marketCapRank <= 0) {
            throw StocksDomainException.validationError("marketCapRank deve ser positivo.");
        }
    }
}
