package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum SupportResistanceFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    PIVOT_POINT("pivotPoint", "Ponto Pivô (PP)", "pivotPoint", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPPORT_1("support1", "Suporte 1 (S1)", "support1", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPPORT_2("support2", "Suporte 2 (S2)", "support2", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPPORT_3("support3", "Suporte 3 (S3)", "support3", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    RESISTANCE_1("resistance1", "Resistência 1 (R1)", "resistance1", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    RESISTANCE_2("resistance2", "Resistência 2 (R2)", "resistance2", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    RESISTANCE_3("resistance3", "Resistência 3 (R3)", "resistance3", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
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

    SupportResistanceFilterField(String apiName, String labelPtBr, String entityProperty, FilterValueType valueType,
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

    @Override public RadarViewKey viewKey() { return RadarViewKey.SUPPORT_RESISTANCE; }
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
