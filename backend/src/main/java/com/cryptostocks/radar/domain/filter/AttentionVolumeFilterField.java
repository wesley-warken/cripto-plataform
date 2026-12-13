package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

public enum AttentionVolumeFilterField implements RadarFilterField {
    RANK("rank", "Rank", "marketCapRank", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    SYMBOL("symbol", "Símbolo", "symbol", FilterValueType.ENUM, Set.of(), List.of(), false, true, false),
    CURRENT_PRICE("currentPrice", "Preço Atual", "currentPriceUsd", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, true),
    DAILY_SIGNED_CHANGE_PCT("dailySignedChangePct", "Variação Diária (%)", "dailySignedChangePct", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    AVG_10D_ABS_CHANGE_PCT("avg10dAbsChangePct", "Média 10d (%)", "avg10dAbsChangePct", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    ATTENTION_VOLUME_RATIO("attentionVolumeRatio", "Razão Volume de Atenção", "attentionVolumeRatio", FilterValueType.NUMERIC, NUM_OPS, List.of(), true, true, false),
    ATTENTION_VOLUME_DIRECTION("attentionVolumeDirection", "Direção", "attentionVolumeDirection", FilterValueType.ENUM, ENUM_OPS, POS_NEG_DIRS, true, true, false),
    ATTENTION_VOLUME_TRIGGERED("attentionVolumeTriggered", "Acionado (>= 2x)", "attentionVolumeTriggered", FilterValueType.BOOLEAN, Set.of(FilterOperator.EQ), List.of(), true, false, false),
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

    AttentionVolumeFilterField(String apiName, String labelPtBr, String entityProperty, FilterValueType valueType,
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

    @Override public RadarViewKey viewKey() { return RadarViewKey.ATTENTION_VOLUME; }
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
