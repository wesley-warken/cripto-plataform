package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.adapter.out.persistence.RdIndicatorHistoryEntity.IndicatorHistoryId;
import com.cryptostocks.radar.adapter.out.persistence.RdOhlcvCandleEntity.CandleId;
import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.domain.enums.CycleStatus;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.IndicatorHistoryRecord;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.model.RadarAsset;
import org.springframework.stereotype.Component;

@Component
public class RadarPersistenceMapper {

    public RadarAsset toDomain(RdAssetEntity e) {
        return new RadarAsset(
            e.getSymbol(),
            e.getName(),
            e.getCoingeckoId(),
            e.getBinanceSymbol(),
            e.isStablecoin(),
            e.getMarketCapRank(),
            e.getMarketCapUsd(),
            e.getCurrentPriceUsd(),
            e.getVolume24hUsd(),
            e.getPriceChangePct24h(),
            e.getPriceDecimalPlaces(),
            e.isInTop250(),
            e.getQuoteSource(),
            e.getQuoteAsOf(),
            e.getUpdatedAt()
        );
    }

    public RdAssetEntity toEntity(RadarAsset a) {
        RdAssetEntity e = new RdAssetEntity();
        e.setSymbol(a.symbol());
        e.setName(a.name());
        e.setCoingeckoId(a.coingeckoId());
        e.setBinanceSymbol(a.binanceSymbol());
        e.setStablecoin(a.isStablecoin());
        e.setMarketCapRank(a.marketCapRank());
        e.setMarketCapUsd(a.marketCapUsd());
        e.setCurrentPriceUsd(a.currentPriceUsd());
        e.setVolume24hUsd(a.volume24hUsd());
        e.setPriceChangePct24h(a.priceChangePct24h());
        e.setPriceDecimalPlaces((short) a.priceDecimalPlaces());
        e.setInTop250(a.inTop250());
        e.setQuoteSource(a.quoteSource());
        e.setQuoteAsOf(a.quoteAsOf());
        e.setUpdatedAt(a.updatedAt());
        return e;
    }

    public CycleExecution toDomain(RdCycleExecutionEntity e) {
        return new CycleExecution(
            e.getCycleId(),
            e.getStartedAt(),
            e.getCompletedAt(),
            CycleStatus.valueOf(e.getStatus()),
            e.getAssetsProcessed(),
            e.getAssetsDegraded(),
            e.getBinanceWeightUsed(),
            e.getAsOf(),
            e.getErrorSummary()
        );
    }

    public RdCycleExecutionEntity toEntity(CycleExecution c) {
        RdCycleExecutionEntity e = new RdCycleExecutionEntity();
        e.setCycleId(c.cycleId());
        e.setStartedAt(c.startedAt());
        e.setCompletedAt(c.completedAt());
        e.setStatus(c.status().name());
        e.setAssetsProcessed(c.assetsProcessed());
        e.setAssetsDegraded(c.assetsDegraded());
        e.setBinanceWeightUsed(c.binanceWeightUsed());
        e.setAsOf(c.asOf());
        e.setErrorSummary(c.errorSummary());
        return e;
    }

    public OhlcvCandle toDomain(RdOhlcvCandleEntity e) {
        return new OhlcvCandle(
            e.getId().getSymbol(),
            RadarTimeframe.fromCode(e.getId().getTimeframe()),
            e.getId().getOpenTime(),
            e.getCloseTime(),
            e.getOpenPrice(),
            e.getHighPrice(),
            e.getLowPrice(),
            e.getClosePrice(),
            e.getVolumeBase(),
            e.getVolumeQuoteUsd(),
            e.isClosed(),
            e.getSource(),
            e.getIngestedAt()
        );
    }

    public RdOhlcvCandleEntity toEntity(OhlcvCandle c) {
        RdOhlcvCandleEntity e = new RdOhlcvCandleEntity();
        e.setId(new CandleId(c.symbol(), c.timeframe().code(), c.openTime()));
        e.setCloseTime(c.closeTime());
        e.setOpenPrice(c.openPrice());
        e.setHighPrice(c.highPrice());
        e.setLowPrice(c.lowPrice());
        e.setClosePrice(c.closePrice());
        e.setVolumeBase(c.volumeBase());
        e.setVolumeQuoteUsd(c.volumeQuoteUsd());
        e.setClosed(c.closed());
        e.setSource(c.source());
        e.setIngestedAt(c.ingestedAt());
        return e;
    }

    public MacroIndicator toDomain(RdMacroIndicatorEntity e) {
        return new MacroIndicator(
            MacroIndicatorKey.valueOf(e.getIndicatorKey()),
            e.getDisplayLabel(),
            e.getNumericValue(),
            e.getUnit(),
            e.getClassification(),
            e.getChangePct24h(),
            RadarFreshnessStatus.valueOf(e.getStatus()),
            e.getSourceProvider(),
            e.getSourceAsOf(),
            e.getLastAttemptAt(),
            e.getLastErrorCode()
        );
    }

    public RdMacroIndicatorEntity toEntity(MacroIndicator m) {
        RdMacroIndicatorEntity e = new RdMacroIndicatorEntity();
        e.setIndicatorKey(m.indicatorKey().name());
        e.setDisplayLabel(m.displayLabel());
        e.setNumericValue(m.numericValue());
        e.setUnit(m.unit());
        e.setClassification(m.classification());
        e.setChangePct24h(m.changePct24h());
        e.setStatus(m.status().name());
        e.setSourceProvider(m.sourceProvider());
        e.setSourceAsOf(m.sourceAsOf());
        e.setLastAttemptAt(m.lastAttemptAt());
        e.setLastErrorCode(m.lastErrorCode());
        return e;
    }

    public AssetTechnicalSnapshot toDomain(RdAssetSnapshotEntity e) {
        return new AssetTechnicalSnapshot(
            e.getSymbol(), e.getCycleId(), e.getName(), e.isStablecoin(), e.getMarketCapRank(),
            e.getCurrentPriceUsd(), e.getMarketCapUsd(), e.getVolume24hUsd(), e.getPriceDecimalPlaces(),
            RadarFreshnessStatus.valueOf(e.getDataStatus()), e.getAsOf(),
            e.getBtcRel1h(), e.getBtcRel1d(), e.getBtcRel7d(), e.getBtcRel30d(), e.getBtcRel120d(),
            e.getPriceChange1hPct(), e.getPriceChange4hPct(),
            e.getPerf1d(), e.getPerf1w(), e.getPerf1m(), e.getPerf3m(), e.getPerf6m(), e.getPerf1y(),
            parseEnum(TrendLevel.class, e.getTrend1h()),
            parseEnum(TrendLevel.class, e.getTrend1hPrev()),
            e.getTrend1hTransition(),
            parseEnum(TrendLevel.class, e.getTrendShortTerm()),
            parseEnum(TrendLevel.class, e.getTrendMediumTerm()),
            parseEnum(TrendLevel.class, e.getTrendLongTerm()),
            parseEnum(TrendLevel.class, e.getTrendShortPrev()),
            parseEnum(TrendLevel.class, e.getTrendMediumPrev()),
            parseEnum(TrendLevel.class, e.getTrendLongPrev()),
            e.getTrendShortTransition(),
            e.getTrendMediumTransition(),
            e.getTrendLongTransition(),
            e.getRsi1h(), e.getRsiMa1h(), e.getRsi4h(), e.getRsiMa4h(),
            e.getRsi1d(), e.getRsiMa1d(), e.getRsi1w(), e.getRsiMa1w(),
            parseEnum(OscillatorZone.class, e.getRsi1hZone()),
            parseEnum(OscillatorZone.class, e.getRsi4hZone()),
            parseEnum(OscillatorZone.class, e.getRsi1dZone()),
            parseEnum(OscillatorZone.class, e.getRsi1wZone()),
            e.getStochFastValue(), e.getStochSlowValue(),
            parseEnum(OscillatorZone.class, e.getStochFastStatus()),
            parseEnum(OscillatorZone.class, e.getStochSlowStatus()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1hDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend4hDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1dDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1wDir()),
            e.getSupertrend1hFlipPrice(), e.getSupertrend4hFlipPrice(),
            e.getSupertrend1dFlipPrice(), e.getSupertrend1wFlipPrice(),
            e.getDailySignedChangePct(), e.getDailyAbsChangePct(), e.getAvg10dAbsChangePct(),
            e.getAttentionVolumeRatio(), e.isAttentionVolumeTriggered(),
            parseEnum(SignedDirection.class, e.getAttentionVolumeDirection()),
            e.getMacdLine(), e.getMacdSignalLine(), e.getMacdHistogram(),
            parseEnum(SignedDirection.class, e.getMacdStatus()),
            e.getBbUpperPrice(), e.getBbMiddlePrice(), e.getBbLowerPrice(),
            parseEnum(RelativePosition.class, e.getBbUpperPosition()),
            parseEnum(RelativePosition.class, e.getBbLowerPosition()),
            parseEnum(RelativePosition.class, e.getSma9Vs12()),
            parseEnum(RelativePosition.class, e.getSma9Vs26()),
            parseEnum(RelativePosition.class, e.getSma9Vs50()),
            parseEnum(RelativePosition.class, e.getSma9Vs100()),
            parseEnum(RelativePosition.class, e.getEma9Vs12()),
            parseEnum(RelativePosition.class, e.getEma9Vs26()),
            parseEnum(RelativePosition.class, e.getEma9Vs50()),
            parseEnum(RelativePosition.class, e.getEma9Vs100()),
            parseEnum(RelativePosition.class, e.getEma12Vs501h()),
            parseEnum(RelativePosition.class, e.getEma12Vs504h()),
            parseEnum(RelativePosition.class, e.getEma12Vs501d()),
            e.getPivotPoint(), e.getSupport1(), e.getSupport2(), e.getSupport3(),
            e.getResistance1(), e.getResistance2(), e.getResistance3()
        );
    }

    public RdAssetSnapshotEntity toEntity(AssetTechnicalSnapshot s) {
        RdAssetSnapshotEntity e = new RdAssetSnapshotEntity();
        e.setSymbol(s.symbol());
        e.setCycleId(s.cycleId());
        e.setName(s.name());
        e.setStablecoin(s.isStablecoin());
        e.setMarketCapRank(s.marketCapRank());
        e.setCurrentPriceUsd(s.currentPriceUsd());
        e.setMarketCapUsd(s.marketCapUsd());
        e.setVolume24hUsd(s.volume24hUsd());
        e.setPriceDecimalPlaces((short) s.priceDecimalPlaces());
        e.setDataStatus(s.dataStatus().name());
        e.setAsOf(s.asOf());

        e.setBtcRel1h(s.btcRel1h());
        e.setBtcRel1d(s.btcRel1d());
        e.setBtcRel7d(s.btcRel7d());
        e.setBtcRel30d(s.btcRel30d());
        e.setBtcRel120d(s.btcRel120d());
        e.setPriceChange1hPct(s.priceChange1hPct());
        e.setPriceChange4hPct(s.priceChange4hPct());
        e.setPerf1d(s.perf1d());
        e.setPerf1w(s.perf1w());
        e.setPerf1m(s.perf1m());
        e.setPerf3m(s.perf3m());
        e.setPerf6m(s.perf6m());
        e.setPerf1y(s.perf1y());

        e.setTrend1h(enumName(s.trend1h()));
        e.setTrend1hPrev(enumName(s.trend1hPrev()));
        e.setTrend1hTransition(s.trend1hTransition());
        e.setTrendShortTerm(enumName(s.trendShortTerm()));
        e.setTrendMediumTerm(enumName(s.trendMediumTerm()));
        e.setTrendLongTerm(enumName(s.trendLongTerm()));
        e.setTrendShortPrev(enumName(s.trendShortPrev()));
        e.setTrendMediumPrev(enumName(s.trendMediumPrev()));
        e.setTrendLongPrev(enumName(s.trendLongPrev()));
        e.setTrendShortTransition(s.trendShortTransition());
        e.setTrendMediumTransition(s.trendMediumTransition());
        e.setTrendLongTransition(s.trendLongTransition());

        e.setRsi1h(s.rsi1h());
        e.setRsiMa1h(s.rsiMa1h());
        e.setRsi4h(s.rsi4h());
        e.setRsiMa4h(s.rsiMa4h());
        e.setRsi1d(s.rsi1d());
        e.setRsiMa1d(s.rsiMa1d());
        e.setRsi1w(s.rsi1w());
        e.setRsiMa1w(s.rsiMa1w());
        e.setRsi1hZone(enumName(s.rsi1hZone()));
        e.setRsi4hZone(enumName(s.rsi4hZone()));
        e.setRsi1dZone(enumName(s.rsi1dZone()));
        e.setRsi1wZone(enumName(s.rsi1wZone()));
        e.setStochFastValue(s.stochFastValue());
        e.setStochSlowValue(s.stochSlowValue());
        e.setStochFastStatus(enumName(s.stochFastStatus()));
        e.setStochSlowStatus(enumName(s.stochSlowStatus()));

        e.setSupertrend1hDir(enumName(s.supertrend1hDir()));
        e.setSupertrend4hDir(enumName(s.supertrend4hDir()));
        e.setSupertrend1dDir(enumName(s.supertrend1dDir()));
        e.setSupertrend1wDir(enumName(s.supertrend1wDir()));
        e.setSupertrend1hFlipPrice(s.supertrend1hFlipPrice());
        e.setSupertrend4hFlipPrice(s.supertrend4hFlipPrice());
        e.setSupertrend1dFlipPrice(s.supertrend1dFlipPrice());
        e.setSupertrend1wFlipPrice(s.supertrend1wFlipPrice());
        e.setDailySignedChangePct(s.dailySignedChangePct());
        e.setDailyAbsChangePct(s.dailyAbsChangePct());
        e.setAvg10dAbsChangePct(s.avg10dAbsChangePct());
        e.setAttentionVolumeRatio(s.attentionVolumeRatio());
        e.setAttentionVolumeTriggered(s.attentionVolumeTriggered());
        e.setAttentionVolumeDirection(enumName(s.attentionVolumeDirection()));
        e.setMacdLine(s.macdLine());
        e.setMacdSignalLine(s.macdSignalLine());
        e.setMacdHistogram(s.macdHistogram());
        e.setMacdStatus(enumName(s.macdStatus()));
        e.setBbUpperPrice(s.bbUpperPrice());
        e.setBbMiddlePrice(s.bbMiddlePrice());
        e.setBbLowerPrice(s.bbLowerPrice());
        e.setBbUpperPosition(enumName(s.bbUpperPosition()));
        e.setBbLowerPosition(enumName(s.bbLowerPosition()));

        e.setSma9Vs12(enumName(s.sma9Vs12()));
        e.setSma9Vs26(enumName(s.sma9Vs26()));
        e.setSma9Vs50(enumName(s.sma9Vs50()));
        e.setSma9Vs100(enumName(s.sma9Vs100()));
        e.setEma9Vs12(enumName(s.ema9Vs12()));
        e.setEma9Vs26(enumName(s.ema9Vs26()));
        e.setEma9Vs50(enumName(s.ema9Vs50()));
        e.setEma9Vs100(enumName(s.ema9Vs100()));
        e.setEma12Vs501h(enumName(s.ema12Vs501h()));
        e.setEma12Vs504h(enumName(s.ema12Vs504h()));
        e.setEma12Vs501d(enumName(s.ema12Vs501d()));
        e.setPivotPoint(s.pivotPoint());
        e.setSupport1(s.support1());
        e.setSupport2(s.support2());
        e.setSupport3(s.support3());
        e.setResistance1(s.resistance1());
        e.setResistance2(s.resistance2());
        e.setResistance3(s.resistance3());
        return e;
    }

    public IndicatorHistoryRecord toDomain(RdIndicatorHistoryEntity e) {
        return new IndicatorHistoryRecord(
            e.getId().getSymbol(),
            e.getId().getRecordedAt(),
            e.getCycleId(),
            e.getCurrentPriceUsd(),
            parseEnum(TrendLevel.class, e.getTrend1h()),
            parseEnum(TrendLevel.class, e.getTrendShortTerm()),
            parseEnum(TrendLevel.class, e.getTrendMediumTerm()),
            parseEnum(TrendLevel.class, e.getTrendLongTerm()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1hDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend4hDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1dDir()),
            parseEnum(SupertrendDirection.class, e.getSupertrend1wDir()),
            parseEnum(SignedDirection.class, e.getMacdStatus()),
            e.getRsi4h(),
            e.getRsi1d()
        );
    }

    public RdIndicatorHistoryEntity toEntity(IndicatorHistoryRecord r) {
        RdIndicatorHistoryEntity e = new RdIndicatorHistoryEntity();
        e.setId(new IndicatorHistoryId(r.symbol(), r.recordedAt()));
        e.setCycleId(r.cycleId());
        e.setCurrentPriceUsd(r.currentPriceUsd());
        e.setTrend1h(enumName(r.trend1h()));
        e.setTrendShortTerm(enumName(r.trendShortTerm()));
        e.setTrendMediumTerm(enumName(r.trendMediumTerm()));
        e.setTrendLongTerm(enumName(r.trendLongTerm()));
        e.setSupertrend1hDir(enumName(r.supertrend1hDir()));
        e.setSupertrend4hDir(enumName(r.supertrend4hDir()));
        e.setSupertrend1dDir(enumName(r.supertrend1dDir()));
        e.setSupertrend1wDir(enumName(r.supertrend1wDir()));
        e.setMacdStatus(enumName(r.macdStatus()));
        e.setRsi4h(r.rsi4h());
        e.setRsi1d(r.rsi1d());
        return e;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Enum.valueOf(type, value);
    }

    private static String enumName(Enum<?> value) {
        return value != null ? value.name() : null;
    }
}
