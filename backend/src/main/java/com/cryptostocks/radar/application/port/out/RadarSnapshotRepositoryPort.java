package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.radar.domain.model.IndicatorHistoryRecord;
import com.cryptostocks.radar.domain.model.RadarAsset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface RadarSnapshotRepositoryPort {

    RadarAsset saveAsset(RadarAsset asset);

    List<RadarAsset> saveAllAssets(Collection<RadarAsset> assets);

    List<RadarAsset> findTop250Assets();

    Optional<RadarAsset> findAssetBySymbol(String symbol);

    List<RadarAsset> findAssetsBySymbols(Collection<String> symbols);

    CycleExecution saveCycle(CycleExecution cycle);

    Optional<CycleExecution> findLatestCycle();

    void saveAllSnapshots(Collection<AssetTechnicalSnapshot> snapshots);

    List<AssetTechnicalSnapshot> findAllSnapshots();

    Optional<AssetTechnicalSnapshot> findSnapshotBySymbol(String symbol);

    List<AssetTechnicalSnapshot> findSnapshotsBySymbols(Collection<String> symbols);

    SnapshotPage querySnapshots(FilterAst ast, Set<String> favoriteSymbols);

    void saveAllIndicatorHistory(Collection<IndicatorHistoryRecord> records);

    Optional<IndicatorHistoryRecord> findLatestHistoryBefore(String symbol, java.time.Instant cutoff);

    record SnapshotPage(
        List<AssetTechnicalSnapshot> items,
        long totalElements,
        int totalPages
    ) {}
}
