package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum PerformanceFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    PERF_1D("perf1d", "Performance Dia (%)", "perf1d", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    PERF_1W("perf1w", "Performance Semana (%)", "perf1w", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    PERF_1M("perf1m", "Performance Mês (%)", "perf1m", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    PERF_3M("perf3m", "Performance 3 Meses (%)", "perf3m", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    PERF_6M("perf6m", "Performance 6 Meses (%)", "perf6m", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    PERF_1Y("perf1y", "Performance 1 Ano (%)", "perf1y", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    TREND_SHORT_TERM("trendShortTerm", "Tendência Curto Prazo", "trendShortTerm", FilterValueType.ENUM, ENUM_OPS, TREND_VALUES, true, true, false),
    IS_STABLECOIN("isStablecoin", "Stablecoin", "stablecoin", FilterValueType.BOOLEAN, Set.of(FilterOperator.EQ), List.of(), true, false, false);

    private final String apiName;
    private final String labelPtBr;
    private final String entityProperty;
    private final FilterValueType valueType;
    private final Set<FilterOperator> allowedOperators;
    private final List<String> allowedEnumValues;
    private final boolean filterable;
    private final boolean sortable;
    private final boolean monetaryUsd;

    PerformanceFilterField(String apiName, String labelPtBr, String entityProperty, FilterValueType valueType,
                           Set<FilterOperator> allowedOperators, List<String> allowedEnumValues,
                           boolean filterable, boolean sortable, boolean monetaryUsd) {
        this.apiName = apiName;
        this.labelPtBr = labelPtBr;
        this.entityProperty = entityProperty;
        this.valueType = valueType;
        this.allowedOperators = allowedOperators;
        this.allowedEnumValues = allowedEnumValues;
        this.filterable = filterable;
        this.sortable = sortable;
        this.monetaryUsd = monetaryUsd;
    }

    @Override public RadarViewKey viewKey() { return RadarViewKey.PERFORMANCE; }
    @Override public String apiName() { return apiName; }
    @Override public String labelPtBr() { return labelPtBr; }
    @Override public String entityProperty() { return entityProperty; }
    @Override public FilterValueType valueType() { return valueType; }
    @Override public Set<FilterOperator> allowedOperators() { return allowedOperators; }
    @Override public List<String> allowedEnumValues() { return allowedEnumValues; }
    @Override public boolean filterable() { return filterable; }
    @Override public boolean sortable() { return sortable; }
    @Override public boolean monetaryUsd() { return monetaryUsd; }
}
