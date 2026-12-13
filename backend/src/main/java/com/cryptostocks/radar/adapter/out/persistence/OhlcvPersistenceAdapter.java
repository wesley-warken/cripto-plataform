package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.OhlcvRepositoryPort;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class OhlcvPersistenceAdapter implements OhlcvRepositoryPort {

    private final RdOhlcvCandleJpaRepository candleRepo;
    private final RadarPersistenceMapper mapper;

    public OhlcvPersistenceAdapter(RdOhlcvCandleJpaRepository candleRepo, RadarPersistenceMapper mapper) {
        this.candleRepo = candleRepo;
        this.mapper = mapper;
    }

    @Override
    public void upsertAll(Collection<OhlcvCandle> candles) {
        if (candles == null || candles.isEmpty()) {
            return;
        }
        candleRepo.saveAll(candles.stream().map(mapper::toEntity).toList());
    }

    @Override
    public List<OhlcvCandle> findLatestCandlesAsc(String symbol, RadarTimeframe timeframe, int limit) {
        if (symbol == null || symbol.isBlank() || timeframe == null || limit <= 0) {
            return List.of();
        }
        List<RdOhlcvCandleEntity> desc = candleRepo.findLatestDesc(
            symbol.trim().toUpperCase(Locale.ROOT),
            timeframe.code(),
            PageRequest.of(0, limit)
        );
        List<OhlcvCandle> result = new ArrayList<>(desc.size());
        for (int i = desc.size() - 1; i >= 0; i--) {
            result.add(mapper.toDomain(desc.get(i)));
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public Map<String, List<OhlcvCandle>> findLatestDailyCandlesBatchAsc(
        Collection<String> symbols,
        int limitPerAsset
    ) {
        if (symbols == null || symbols.isEmpty() || limitPerAsset <= 0) {
            return Map.of();
        }
        Map<String, List<OhlcvCandle>> out = new LinkedHashMap<>();
        PageRequest page = PageRequest.of(0, limitPerAsset);
        for (String rawSymbol : symbols) {
            if (rawSymbol == null || rawSymbol.isBlank()) {
                continue;
            }
            String sym = rawSymbol.trim().toUpperCase(Locale.ROOT);
            List<RdOhlcvCandleEntity> desc = candleRepo.findLatestClosedDailyDesc(sym, page);
            if (!desc.isEmpty()) {
                List<OhlcvCandle> asc = new ArrayList<>(desc.size());
                for (int i = desc.size() - 1; i >= 0; i--) {
                    asc.add(mapper.toDomain(desc.get(i)));
                }
                out.put(sym, Collections.unmodifiableList(asc));
            }
        }
        return Collections.unmodifiableMap(out);
    }
}
