package com.cryptostocks.stocks.domain.service;

import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates sector returns with explicit monitoredStockCount and smallSampleWarning (< 8) (FR-005).
 */
public final class SectorPerformanceAggregator {

    public static final int SMALL_SAMPLE_THRESHOLD = 8;

    public record StockReturnInput(String ticker, SectorCode sectorCode, BigDecimal periodReturnPct) {
    }

    public record SectorAggregate(
        SectorCode sectorCode,
        SectorPeriod period,
        String sectorNamePt,
        BigDecimal returnPct,
        int monitoredStockCount,
        boolean smallSampleWarning,
        String leaderTicker,
        String laggardTicker,
        Instant calculatedAsOf
    ) {
    }

    public List<SectorAggregate> aggregate(
        SectorPeriod period,
        List<StockReturnInput> inputs,
        Instant calculatedAsOf
    ) {
        Map<SectorCode, List<StockReturnInput>> grouped = new EnumMap<>(SectorCode.class);
        for (SectorCode code : SectorCode.values()) {
            grouped.put(code, new ArrayList<>());
        }
        if (inputs != null) {
            for (StockReturnInput input : inputs) {
                if (input != null && input.sectorCode() != null && input.periodReturnPct() != null) {
                    grouped.get(input.sectorCode()).add(input);
                }
            }
        }

        List<SectorAggregate> result = new ArrayList<>();
        for (Map.Entry<SectorCode, List<StockReturnInput>> entry : grouped.entrySet()) {
            SectorCode code = entry.getKey();
            List<StockReturnInput> items = entry.getValue();
            int count = items.size();
            boolean smallSample = count < SMALL_SAMPLE_THRESHOLD;
            if (count == 0) {
                result.add(new SectorAggregate(
                    code,
                    period,
                    code.displayNamePt(),
                    BigDecimal.ZERO.setScale(4, RoundingMode.HALF_EVEN),
                    0,
                    true,
                    null,
                    null,
                    calculatedAsOf
                ));
                continue;
            }
            BigDecimal sum = BigDecimal.ZERO;
            for (StockReturnInput item : items) {
                sum = sum.add(item.periodReturnPct());
            }
            BigDecimal avg = sum.divide(BigDecimal.valueOf(count), StocksConstants.DECIMAL_MC)
                .setScale(4, RoundingMode.HALF_EVEN);
            String leader = items.stream()
                .max(Comparator.comparing(StockReturnInput::periodReturnPct))
                .map(StockReturnInput::ticker)
                .orElse(null);
            String laggard = items.stream()
                .min(Comparator.comparing(StockReturnInput::periodReturnPct))
                .map(StockReturnInput::ticker)
                .orElse(null);
            result.add(new SectorAggregate(
                code,
                period,
                code.displayNamePt(),
                avg,
                count,
                smallSample,
                leader,
                laggard,
                calculatedAsOf
            ));
        }
        return List.copyOf(result);
    }
}
