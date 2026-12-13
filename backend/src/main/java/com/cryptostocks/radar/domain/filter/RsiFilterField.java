package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum RsiFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    RSI_1H("rsi1h", "RSI 1h", "rsi1h", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_MA_1H("rsiMa1h", "Média RSI 1h", "rsiMa1h", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_1H_ZONE("rsi1hZone", "Zona RSI 1h", "rsi1hZone", FilterValueType.ENUM, ENUM_OPS, RSI_STOCH_ZONES, true, false, false),
    RSI_4H("rsi4h", "RSI 4h", "rsi4h", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_MA_4H("rsiMa4h", "Média RSI 4h", "rsiMa4h", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_4H_ZONE("rsi4hZone", "Zona RSI 4h", "rsi4hZone", FilterValueType.ENUM, ENUM_OPS, RSI_STOCH_ZONES, true, false, false),
    RSI_1D("rsi1d", "RSI Diário", "rsi1d", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_MA_1D("rsiMa1d", "Média RSI Diário", "rsiMa1d", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_1D_ZONE("rsi1dZone", "Zona RSI Diário", "rsi1dZone", FilterValueType.ENUM, ENUM_OPS, RSI_STOCH_ZONES, true, false, false),
    RSI_1W("rsi1w", "RSI Semanal", "rsi1w", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_MA_1W("rsiMa1w", "Média RSI Semanal", "rsiMa1w", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    RSI_1W_ZONE("rsi1wZone", "Zona RSI Semanal", "rsi1wZone", FilterValueType.ENUM, ENUM_OPS, RSI_STOCH_ZONES, true, false, false),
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

    RsiFilterField(String apiName, String labelPtBr, String entityProperty, FilterValueType valueType,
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

    @Override public RadarViewKey viewKey() { return RadarViewKey.RSI; }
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
