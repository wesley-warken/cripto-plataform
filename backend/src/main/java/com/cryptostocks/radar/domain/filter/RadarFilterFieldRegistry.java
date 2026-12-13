package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.RadarViewKey;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class RadarFilterFieldRegistry {

    private static final Map<RadarViewKey, List<RadarFilterField>> FIELDS_BY_VIEW = new EnumMap<>(RadarViewKey.class);
    private static final Map<RadarViewKey, Map<String, RadarFilterField>> LOOKUP_BY_VIEW = new EnumMap<>(RadarViewKey.class);

    static {
        register(RadarViewKey.BTC_ALT, List.of(BtcAltFilterField.values()));
        register(RadarViewKey.PERFORMANCE, List.of(PerformanceFilterField.values()));
        register(RadarViewKey.TRENDS, List.of(TrendsFilterField.values()));
        register(RadarViewKey.RSI, List.of(RsiFilterField.values()));
        register(RadarViewKey.STOCHASTIC, List.of(StochasticFilterField.values()));
        register(RadarViewKey.SUPERTREND, List.of(SupertrendFilterField.values()));
        register(RadarViewKey.ATTENTION_VOLUME, List.of(AttentionVolumeFilterField.values()));
        register(RadarViewKey.MACD, List.of(MacdFilterField.values()));
        register(RadarViewKey.BOLLINGER, List.of(BollingerFilterField.values()));
        register(RadarViewKey.MOVING_AVERAGES, List.of(MovingAveragesFilterField.values()));
        register(RadarViewKey.SUPPORT_RESISTANCE, List.of(SupportResistanceFilterField.values()));
    }

    private RadarFilterFieldRegistry() {}

    private static void register(RadarViewKey viewKey, List<RadarFilterField> fields) {
        FIELDS_BY_VIEW.put(viewKey, List.copyOf(fields));
        Map<String, RadarFilterField> map = new LinkedHashMap<>();
        for (RadarFilterField field : fields) {
            map.put(field.apiName(), field);
        }
        LOOKUP_BY_VIEW.put(viewKey, Map.copyOf(map));
    }

    public static List<RadarFilterField> fieldsFor(RadarViewKey viewKey) {
        return FIELDS_BY_VIEW.getOrDefault(viewKey, List.of());
    }

    public static Optional<RadarFilterField> find(RadarViewKey viewKey, String apiName) {
        if (viewKey == null || apiName == null || apiName.isBlank()) {
            return Optional.empty();
        }
        Map<String, RadarFilterField> viewMap = LOOKUP_BY_VIEW.get(viewKey);
        if (viewMap == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(viewMap.get(apiName.trim()));
    }
}
