package com.cryptostocks.stocks.api;

import java.math.BigDecimal;

public record StockSearchResultDto(
    String ticker,
    String companyName,
    String exchange,
    String sectorNamePt,
    boolean top200,
    BigDecimal lastPriceUsd
) {
}
