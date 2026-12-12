package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.deepchart.ChartReading;

/**
 * Exact DecimalString representation for support/resistance regions (zero double/float).
 */
public record PriceRegionItem(
    String priceLow,
    String priceHigh,
    String note
) {
    public static PriceRegionItem from(ChartReading.PriceRegion domain) {
        return new PriceRegionItem(
            domain.priceLow().toPlainString(),
            domain.priceHigh().toPlainString(),
            domain.note()
        );
    }
}
