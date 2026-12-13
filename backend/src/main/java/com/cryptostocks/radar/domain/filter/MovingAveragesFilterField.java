package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum MovingAveragesFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    MA_9_VS_12("ma9Vs12", "Média 9 vs 12", "ema9Vs12", "sma9Vs12", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    MA_9_VS_26("ma9Vs26", "Média 9 vs 26", "ema9Vs26", "sma9Vs26", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    MA_9_VS_50("ma9Vs50", "Média 9 vs 50", "ema9Vs50", "sma9Vs50", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    MA_9_VS_100("ma9Vs100", "Média 9 vs 100", "ema9Vs100", "sma9Vs100", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    EMA_12_VS_50_1H("ema12Vs50_1h", "EMA 12 x 50 (1h)", "ema12Vs501h", "ema12Vs501h", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    EMA_12_VS_50_4H("ema12Vs50_4h", "EMA 12 x 50 (4h)", "ema12Vs504h", "ema12Vs504h", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    EMA_12_VS_50_1D("ema12Vs50_1d", "EMA 12 x 50 (Diário)", "ema12Vs501d", "ema12Vs501d", FilterValueType.ENUM, ENUM_OPS, ABOVE_BELOW_POS, true, true, false),
    IS_STABLECOIN("isStablecoin", "Stablecoin", "stablecoin", "stablecoin", FilterValueType.BOOLEAN, Set.of(FilterOperator.EQ), List.of(), true, false, false);

    private final String apiName;
    private final String labelPtBr;
    private final String emaProperty;
    private final String smaProperty;
    private final FilterValueType valueType;
    private final Set<FilterOperator> allowedOperators;
    private final List<String> allowedEnumValues;
    private final boolean filterable;
    private final boolean sortable;
    private final boolean monetaryUsd;

    MovingAveragesFilterField(String apiName, String labelPtBr, String emaProperty, String smaProperty,
                              FilterValueType valueType, Set<FilterOperator> allowedOperators,
                              List<String> allowedEnumValues, boolean filterable, boolean sortable, boolean monetaryUsd) {
        this.apiName = apiName;
        this.labelPtBr = labelPtBr;
        this.emaProperty = emaProperty;
        this.smaProperty = smaProperty;
        this.valueType = valueType;
        this.allowedOperators = allowedOperators;
        this.allowedEnumValues = allowedEnumValues;
        this.filterable = filterable;
        this.sortable = sortable;
        this.monetaryUsd = monetaryUsd;
    }

    @Override public RadarViewKey viewKey() { return RadarViewKey.MOVING_AVERAGES; }
    @Override public String apiName() { return apiName; }
    @Override public String labelPtBr() { return labelPtBr; }
    @Override public String entityProperty() { return emaProperty; }
    @Override public FilterValueType valueType() { return valueType; }
    @Override public Set<FilterOperator> allowedOperators() { return allowedOperators; }
    @Override public List<String> allowedEnumValues() { return allowedEnumValues; }
    @Override public boolean filterable() { return filterable; }
    @Override public boolean sortable() { return sortable; }
    @Override public boolean monetaryUsd() { return monetaryUsd; }

    @Override
    public String resolveEntityProperty(MovingAverageType maType) {
        return maType == MovingAverageType.SMA ? smaProperty : emaProperty;
    }
}
