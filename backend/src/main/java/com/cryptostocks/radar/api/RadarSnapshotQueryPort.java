package com.cryptostocks.radar.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RadarSnapshotQueryPort {

    List<RadarAssetSnapshotView> findAllCurrentSnapshots();

    Optional<RadarAssetSnapshotView> findCurrentSnapshotBySymbol(String symbol);

    List<RadarAssetSnapshotView> findCurrentSnapshotsBySymbols(Collection<String> symbols);

    RadarMacroSummaryView getCurrentMacroSummary();

    Optional<RadarInlineChartView> findInlineChartData(
        String symbol,
        RadarTimeframe timeframe,
        CurrencyCode currency,
        int limit
    );
}
