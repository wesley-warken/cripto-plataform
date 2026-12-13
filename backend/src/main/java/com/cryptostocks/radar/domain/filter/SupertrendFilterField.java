package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum SupertrendFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPERTREND_1H_DIR("supertrend1hDir", "Supertrend 1h", "supertrend1hDir", FilterValueType.ENUM, ENUM_OPS, ALTA_BAIXA_DIRS, true, true, false),
    SUPERTREND_1H_FLIP("supertrend1hFlipPrice", "Preço Virada 1h", "supertrend1hFlipPrice", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPERTREND_4H_DIR("supertrend4hDir", "Supertrend 4h", "supertrend4hDir", FilterValueType.ENUM, ENUM_OPS, ALTA_BAIXA_DIRS, true, true, false),
    SUPERTREND_4H_FLIP("supertrend4hFlipPrice", "Preço Virada 4h", "supertrend4hFlipPrice", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPERTREND_1D_DIR("supertrend1dDir", "Supertrend Diário", "supertrend1dDir", FilterValueType.ENUM, ENUM_OPS, ALTA_BAIXA_DIRS, true, true, false),
    SUPERTREND_1D_FLIP("supertrend1dFlipPrice", "Preço Virada Diário", "supertrend1dFlipPrice", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    SUPERTREND_1W_DIR("supertrend1wDir", "Supertrend Semanal", "supertrend1wDir", FilterValueType.ENUM, ENUM_OPS, ALTA_BAIXA_DIRS, true, true, false),
    SUPERTREND_1W_FLIP("supertrend1wFlipPrice", "Preço Virada Semanal", "supertrend1wFlipPrice", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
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

    SupertrendFilterField(String apiName, String labelPtBr, String entityProperty, FilterValueType valueType,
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

    @Override public RadarViewKey viewKey() { return RadarViewKey.SUPERTREND; }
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
