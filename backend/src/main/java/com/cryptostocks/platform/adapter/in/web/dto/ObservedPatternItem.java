package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.deepchart.ChartReading;

public record ObservedPatternItem(
    String name,
    String description,
    String confidenceLabel
) {
    public static ObservedPatternItem from(ChartReading.ObservedPattern domain) {
        return new ObservedPatternItem(
            domain.name(),
            domain.description(),
            domain.confidenceLabel().name()
        );
    }
}
