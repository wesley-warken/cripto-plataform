package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.List;
import java.util.Set;

/**
 * Closed, compile-time sealed whitelist of filterable and sortable fields across all 11 Radar views.
 * Eliminates SQL/JPQL injection by design: user tokens are resolved exclusively to enum constants.
 */
public sealed interface RadarFilterField permits
    BtcAltFilterField,
    PerformanceFilterField,
    TrendsFilterField,
    RsiFilterField,
    StochasticFilterField,
    SupertrendFilterField,
    AttentionVolumeFilterField,
    MacdFilterField,
    BollingerFilterField,
    MovingAveragesFilterField,
    SupportResistanceFilterField {

    Set<FilterOperator> NUM_OPS = Set.of(
        FilterOperator.EQ, FilterOperator.GT, FilterOperator.GTE, FilterOperator.LT, FilterOperator.LTE
    );
    Set<FilterOperator> ENUM_OPS = Set.of(FilterOperator.EQ, FilterOperator.IN);
    List<String> POS_NEG_DIRS = List.of("POSITIVO", "NEGATIVO");
    List<String> ABOVE_BELOW_POS = List.of("ACIMA", "ABAIXO");
    List<String> RSI_STOCH_ZONES = List.of("SOBREVENDIDO", "NEUTRO", "SOBRECOMPRADO");
    List<String> ALTA_BAIXA_DIRS = List.of("ALTA", "BAIXA");
    List<String> TREND_VALUES = List.of("ALTA_FORTE", "ALTA", "NEUTRA", "BAIXA", "BAIXA_FORTE");

    RadarViewKey viewKey();

    String apiName();

    String labelPtBr();

    String entityProperty();

    FilterValueType valueType();

    Set<FilterOperator> allowedOperators();

    List<String> allowedEnumValues();

    boolean filterable();

    boolean sortable();

    boolean monetaryUsd();

    default String resolveEntityProperty(MovingAverageType maType) {
        return entityProperty();
    }
}
