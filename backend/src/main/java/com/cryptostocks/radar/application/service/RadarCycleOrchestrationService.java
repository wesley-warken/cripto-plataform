package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.api.RadarCycleCompletedEvent;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.RunRadarCycleUseCase;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort;
import com.cryptostocks.radar.application.port.out.BinanceMarketPort.SpotTicker;
import com.cryptostocks.radar.application.port.out.CoinGeckoMarketPort;
import com.cryptostocks.radar.application.port.out.CoinGeckoMarketPort.CoinGeckoMarketCoin;
import com.cryptostocks.radar.application.port.out.OhlcvRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.BollingerSeriesResult;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.MacdValues;
import com.cryptostocks.radar.application.port.out.TechnicalSeriesPort.RsiSeriesResult;
import com.cryptostocks.radar.domain.enums.CycleStatus;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.ClassicPivotLevels;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.IndicatorHistoryRecord;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.model.RadarAsset;
import com.cryptostocks.radar.domain.service.AdaptiveDecimalPrecisionPolicy;
import com.cryptostocks.radar.domain.service.AttentionVolumeCalculator;
import com.cryptostocks.radar.domain.service.AttentionVolumeCalculator.AttentionVolumeResult;
import com.cryptostocks.radar.domain.service.BollingerPositionClassifier;
import com.cryptostocks.radar.domain.service.BollingerPositionClassifier.BollingerPositions;
import com.cryptostocks.radar.domain.service.BtcRelativeStrengthCalculator;
import com.cryptostocks.radar.domain.service.ClassicPivotPointsCalculator;
import com.cryptostocks.radar.domain.service.MacdStatusClassifier;
import com.cryptostocks.radar.domain.service.MovingAverageAlignmentCalculator;
import com.cryptostocks.radar.domain.service.RsiZoneClassifier;
import com.cryptostocks.radar.domain.service.StochasticCalculator;
import com.cryptostocks.radar.domain.service.StochasticCalculator.StochasticResult;
import com.cryptostocks.radar.domain.service.SupertrendDirectionResolver;
import com.cryptostocks.radar.domain.service.SupertrendDirectionResolver.SupertrendResult;
import com.cryptostocks.radar.domain.service.TrendMatrixClassifier;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Central Top-250 Crypto ingestion and 5-minute technical computation orchestrator.
 * All outbound HTTP calls run strictly outside DB transactions; stale-while-revalidate
 * preserves prior valid snapshots whenever upstream sources degrade or rate-limit.
 */
@Service
public class RadarCycleOrchestrationService implements RunRadarCycleUseCase {

    private static final Logger log = LoggerFactory.getLogger(RadarCycleOrchestrationService.class);
    private static final BigDecimal BB_MULTIPLIER = new BigDecimal("2");

    private final RadarSnapshotRepositoryPort snapshotRepository;
    private final OhlcvRepositoryPort ohlcvRepository;
    private final BinanceMarketPort binanceMarket;
    private final CoinGeckoMarketPort coinGeckoMarket;
    private final TechnicalSeriesPort technicalSeries;
    private final TextSanitizerPort textSanitizer;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;
    private final CacheManager cacheManager;
    private final Clock clock;

    private final BtcRelativeStrengthCalculator btcRelCalc = new BtcRelativeStrengthCalculator();
    private final RsiZoneClassifier rsiClassifier = new RsiZoneClassifier();
    private final StochasticCalculator stochCalc = new StochasticCalculator();
    private final SupertrendDirectionResolver supertrendResolver = new SupertrendDirectionResolver();
    private final AttentionVolumeCalculator attentionCalc = new AttentionVolumeCalculator();
    private final MacdStatusClassifier macdClassifier = new MacdStatusClassifier();
    private final BollingerPositionClassifier bbClassifier = new BollingerPositionClassifier();
    private final MovingAverageAlignmentCalculator maClassifier = new MovingAverageAlignmentCalculator();
    private final ClassicPivotPointsCalculator pivotCalc = new ClassicPivotPointsCalculator();
    private final TrendMatrixClassifier trendClassifier = new TrendMatrixClassifier();
    private final AdaptiveDecimalPrecisionPolicy precisionPolicy = new AdaptiveDecimalPrecisionPolicy();

    public RadarCycleOrchestrationService(
        RadarSnapshotRepositoryPort snapshotRepository,
        OhlcvRepositoryPort ohlcvRepository,
        BinanceMarketPort binanceMarket,
        CoinGeckoMarketPort coinGeckoMarket,
        TechnicalSeriesPort technicalSeries,
        TextSanitizerPort textSanitizer,
        ApplicationEventPublisher eventPublisher,
        TransactionOperations transactionOperations,
        CacheManager cacheManager,
        Clock clock
    ) {
        this.snapshotRepository = snapshotRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.binanceMarket = binanceMarket;
        this.coinGeckoMarket = coinGeckoMarket;
        this.technicalSeries = technicalSeries;
        this.textSanitizer = textSanitizer;
        this.eventPublisher = eventPublisher;
        this.transactionOperations = transactionOperations;
        this.cacheManager = cacheManager;
        this.clock = clock;
    }

    @Override
    public int refreshSpotQuotes60s() {
        Map<String, SpotTicker> tickers = binanceMarket.fetchAllUsdtSpotTickers();
        if (tickers.isEmpty()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        Integer updatedCount = transactionOperations.execute(_ -> {
            List<RadarAsset> assets = snapshotRepository.findTop250Assets();
            List<RadarAsset> updated = new ArrayList<>();
            for (RadarAsset asset : assets) {
                SpotTicker ticker = tickers.get(asset.symbol());
                if (ticker != null) {
                    int decPlaces = precisionPolicy.resolveDecimalPlaces(ticker.lastPriceUsd());
                    updated.add(new RadarAsset(
                        asset.symbol(), asset.name(), asset.coingeckoId(), ticker.binancePair(),
                        asset.isStablecoin(), asset.marketCapRank(), asset.marketCapUsd(),
                        ticker.lastPriceUsd(), ticker.quoteVolume24hUsd(), ticker.priceChangePct24h(),
                        decPlaces, true, "BINANCE", ticker.observedAt(), now
                    ));
                }
            }
            if (!updated.isEmpty()) {
                snapshotRepository.saveAllAssets(updated);
            }
            return updated.size();
        });
        evictCache("radar:quotes");
        return updatedCount != null ? updatedCount : 0;
    }

    @Override
    public int reconcileOhlcvCandles() {
        List<RadarAsset> assets = snapshotRepository.findTop250Assets();
        if (assets.isEmpty()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        List<OhlcvCandle> collected = new ArrayList<>();
        for (RadarAsset asset : assets) {
            if (asset.binanceSymbol() != null && !asset.binanceSymbol().isBlank()) {
                collected.addAll(binanceMarket.fetchKlines(asset.symbol(), asset.binanceSymbol(), RadarTimeframe.H1, 5));
                collected.addAll(binanceMarket.fetchKlines(asset.symbol(), asset.binanceSymbol(), RadarTimeframe.H4, 3));
                collected.addAll(binanceMarket.fetchKlines(asset.symbol(), asset.binanceSymbol(), RadarTimeframe.D1, 3));
                collected.addAll(binanceMarket.fetchKlines(asset.symbol(), asset.binanceSymbol(), RadarTimeframe.W1, 2));
            } else if (asset.isStablecoin()) {
                collected.addAll(buildSyntheticStableCandles(asset, now));
            }
        }
        if (!collected.isEmpty()) {
            transactionOperations.executeWithoutResult(_ -> ohlcvRepository.upsertAll(collected));
        }
        return collected.size();
    }

    @Override
    public CycleExecution runTechnicalCycle() {
        Instant startedAt = Instant.now(clock);
        UUID cycleId = UUID.randomUUID();

        // 1. Outbound HTTP refreshes strictly outside any DB transaction
        List<CoinGeckoMarketCoin> cgCoins = safeCall(coinGeckoMarket::fetchTop250Markets, List.of());
        Map<String, SpotTicker> binanceTickers = safeCall(binanceMarket::fetchAllUsdtSpotTickers, Map.of());
        int binanceWeight = binanceMarket.lastObservedUsedWeight1m();

        // 2. Persist RUNNING cycle & merge universe metadata
        List<RadarAsset> universe = transactionOperations.execute(_ -> {
            snapshotRepository.saveCycle(new CycleExecution(
                cycleId, startedAt, null, CycleStatus.RUNNING, 0, 0, binanceWeight, startedAt, null
            ));
            return mergeUniverseAssets(cgCoins, binanceTickers, startedAt);
        });

        if (universe == null || universe.isEmpty()) {
            CycleExecution failed = new CycleExecution(
                cycleId, startedAt, Instant.now(clock), CycleStatus.FAILED, 0, 0,
                binanceWeight, startedAt, "No Top-250 crypto assets available in database or upstream"
            );
            transactionOperations.executeWithoutResult(_ -> snapshotRepository.saveCycle(failed));
            return failed;
        }

        // 3. Load existing snapshots and compute BTC reference returns first
        Map<String, AssetTechnicalSnapshot> priorSnapshots = new HashMap<>();
        for (AssetTechnicalSnapshot s : snapshotRepository.findAllSnapshots()) {
            priorSnapshots.put(s.symbol(), s);
        }

        List<OhlcvCandle> btc1h = ohlcvRepository.findLatestCandlesAsc("BTC", RadarTimeframe.H1, 60);
        List<OhlcvCandle> btc1d = ohlcvRepository.findLatestCandlesAsc("BTC", RadarTimeframe.D1, 130);
        List<BigDecimal> btc1hCloses = btc1h.stream().map(OhlcvCandle::closePrice).toList();
        List<BigDecimal> btc1dCloses = btc1d.stream().map(OhlcvCandle::closePrice).toList();

        BigDecimal btcRet1h = btcRelCalc.calculateReturnPct(btc1hCloses, 1);
        BigDecimal btcRet1d = btcRelCalc.calculateReturnPct(btc1dCloses, 1);
        BigDecimal btcRet7d = btcRelCalc.calculateReturnPct(btc1dCloses, 7);
        BigDecimal btcRet30d = btcRelCalc.calculateReturnPct(btc1dCloses, 30);
        BigDecimal btcRet120d = btcRelCalc.calculateReturnPct(btc1dCloses, 120);

        Instant asOf = Instant.now(clock);
        List<AssetTechnicalSnapshot> nextSnapshots = new ArrayList<>(universe.size());
        List<IndicatorHistoryRecord> historyBatch = new ArrayList<>(universe.size());
        List<String> updatedSymbols = new ArrayList<>(universe.size());
        int processed = 0;
        int degraded = 0;

        for (RadarAsset asset : universe) {
            try {
                AssetTechnicalSnapshot prev = priorSnapshots.get(asset.symbol());
                boolean quoteFresh = binanceTickers.containsKey(asset.symbol()) || !cgCoins.isEmpty();
                AssetTechnicalSnapshot computed = computeAssetSnapshot(
                    cycleId, asset, prev, quoteFresh, asOf,
                    btcRet1h, btcRet1d, btcRet7d, btcRet30d, btcRet120d
                );
                nextSnapshots.add(computed);
                updatedSymbols.add(asset.symbol());
                if (computed.dataStatus() == RadarFreshnessStatus.STALE) {
                    degraded++;
                } else {
                    processed++;
                }
                historyBatch.add(new IndicatorHistoryRecord(
                    computed.symbol(),
                    asOf,
                    cycleId,
                    computed.currentPriceUsd(),
                    computed.trend1h(),
                    computed.trendShortTerm(),
                    computed.trendMediumTerm(),
                    computed.trendLongTerm(),
                    computed.supertrend1hDir(),
                    computed.supertrend4hDir(),
                    computed.supertrend1dDir(),
                    computed.supertrend1wDir(),
                    computed.macdStatus(),
                    computed.rsi4h(),
                    computed.rsi1d()
                ));
            } catch (RuntimeException ex) {
                log.warn("Error computing snapshot for {}: {}",
                    textSanitizer.sanitizeForLog(asset.symbol()),
                    textSanitizer.sanitizeForLog(ex.getMessage()));
                AssetTechnicalSnapshot prev = priorSnapshots.get(asset.symbol());
                if (prev != null) {
                    nextSnapshots.add(prev.markStale(cycleId));
                }
                degraded++;
            }
        }

        CycleStatus finalStatus = degraded == 0
            ? CycleStatus.COMPLETED
            : (processed > 0 ? CycleStatus.PARTIAL_DEGRADED : CycleStatus.PARTIAL_DEGRADED);
        boolean stale = degraded > 0;
        RadarFreshnessStatus freshness = stale ? RadarFreshnessStatus.STALE : RadarFreshnessStatus.FRESH;

        CycleExecution completedCycle = new CycleExecution(
            cycleId,
            startedAt,
            Instant.now(clock),
            finalStatus,
            processed,
            degraded,
            binanceWeight,
            asOf,
            degraded > 0 ? "Degraded assets kept via stale-while-revalidate: " + degraded : null
        );

        transactionOperations.executeWithoutResult(_ -> {
            snapshotRepository.saveCycle(completedCycle);
            snapshotRepository.saveAllSnapshots(nextSnapshots);
            snapshotRepository.saveAllIndicatorHistory(historyBatch);
            eventPublisher.publishEvent(new RadarCycleCompletedEvent(
                cycleId, asOf, processed, degraded, stale, freshness, updatedSymbols
            ));
        });

        evictCache("radar:query");
        evictCache("radar:quotes");
        return completedCycle;
    }

    private List<RadarAsset> mergeUniverseAssets(
        List<CoinGeckoMarketCoin> cgCoins,
        Map<String, SpotTicker> binanceTickers,
        Instant now
    ) {
        if (cgCoins.isEmpty()) {
            return snapshotRepository.findTop250Assets();
        }
        List<RadarAsset> merged = new ArrayList<>(cgCoins.size());
        for (CoinGeckoMarketCoin coin : cgCoins) {
            SpotTicker bt = binanceTickers.get(coin.symbol());
            BigDecimal price = bt != null ? bt.lastPriceUsd() : coin.currentPriceUsd();
            BigDecimal volume = bt != null && bt.quoteVolume24hUsd().signum() > 0
                ? bt.quoteVolume24hUsd()
                : coin.volume24hUsd();
            BigDecimal pct24h = bt != null && bt.priceChangePct24h() != null
                ? bt.priceChangePct24h()
                : coin.priceChangePct24h();
            String source = bt != null ? "BINANCE" : "COINGECKO";
            int decPlaces = precisionPolicy.resolveDecimalPlaces(price);
            merged.add(new RadarAsset(
                coin.symbol(),
                coin.name(),
                coin.coingeckoId(),
                bt != null ? bt.binancePair() : null,
                coin.stablecoin(),
                coin.marketCapRank(),
                coin.marketCapUsd(),
                price,
                volume,
                pct24h,
                decPlaces,
                true,
                source,
                now,
                now
            ));
        }
        return snapshotRepository.saveAllAssets(merged);
    }

    private AssetTechnicalSnapshot computeAssetSnapshot(
        UUID cycleId,
        RadarAsset asset,
        AssetTechnicalSnapshot prev,
        boolean quoteFresh,
        Instant asOf,
        BigDecimal btcRet1h,
        BigDecimal btcRet1d,
        BigDecimal btcRet7d,
        BigDecimal btcRet30d,
        BigDecimal btcRet120d
    ) {
        String sym = asset.symbol();
        List<OhlcvCandle> c1h = ohlcvRepository.findLatestCandlesAsc(sym, RadarTimeframe.H1, 120);
        List<OhlcvCandle> c4h = ohlcvRepository.findLatestCandlesAsc(sym, RadarTimeframe.H4, 120);
        List<OhlcvCandle> c1d = ohlcvRepository.findLatestCandlesAsc(sym, RadarTimeframe.D1, 400);
        List<OhlcvCandle> c1w = ohlcvRepository.findLatestCandlesAsc(sym, RadarTimeframe.W1, 60);

        List<BigDecimal> closes1h = c1h.stream().map(OhlcvCandle::closePrice).toList();
        List<BigDecimal> closes4h = c4h.stream().map(OhlcvCandle::closePrice).toList();
        List<BigDecimal> closes1d = c1d.stream().map(OhlcvCandle::closePrice).toList();

        // Performance & BTC x ALT
        BigDecimal chg1h = btcRelCalc.calculateReturnPct(closes1h, 1);
        BigDecimal chg4h = btcRelCalc.calculateReturnPct(closes4h, 1);
        BigDecimal perf1d = btcRelCalc.calculateReturnPct(closes1d, 1);
        BigDecimal perf1w = btcRelCalc.calculateReturnPct(closes1d, 7);
        BigDecimal perf1m = btcRelCalc.calculateReturnPct(closes1d, 30);
        BigDecimal perf3m = btcRelCalc.calculateReturnPct(closes1d, 90);
        BigDecimal perf6m = btcRelCalc.calculateReturnPct(closes1d, 180);
        BigDecimal perf1y = btcRelCalc.calculateReturnPct(closes1d, 365);

        BigDecimal ret120d = btcRelCalc.calculateReturnPct(closes1d, 120);
        BigDecimal btcRel1h = btcRelCalc.calculateBtcRelativePct(sym, chg1h, btcRet1h);
        BigDecimal btcRel1d = btcRelCalc.calculateBtcRelativePct(sym, perf1d, btcRet1d);
        BigDecimal btcRel7d = btcRelCalc.calculateBtcRelativePct(sym, perf1w, btcRet7d);
        BigDecimal btcRel30d = btcRelCalc.calculateBtcRelativePct(sym, perf1m, btcRet30d);
        BigDecimal btcRel120d = btcRelCalc.calculateBtcRelativePct(sym, ret120d, btcRet120d);

        // RSI(14) + MA(14)
        RsiSeriesResult rsi1hRes = technicalSeries.calculateRsiSeries(c1h, 14, 14);
        RsiSeriesResult rsi4hRes = technicalSeries.calculateRsiSeries(c4h, 14, 14);
        RsiSeriesResult rsi1dRes = technicalSeries.calculateRsiSeries(c1d, 14, 14);
        RsiSeriesResult rsi1wRes = technicalSeries.calculateRsiSeries(c1w, 14, 14);

        OscillatorZone rsi1hZone = rsiClassifier.classify(rsi1hRes.latestRsi());
        OscillatorZone rsi4hZone = rsiClassifier.classify(rsi4hRes.latestRsi());
        OscillatorZone rsi1dZone = rsiClassifier.classify(rsi1dRes.latestRsi());
        OscillatorZone rsi1wZone = rsiClassifier.classify(rsi1wRes.latestRsi());

        // Stochastic Fast & Slow
        StochasticResult stoch = stochCalc.calculate(c1d);

        // Supertrend(10, 3.0) with tie-break preservation
        SupertrendResult st1h = supertrendResolver.computeFromAtrSeries(
            c1h, technicalSeries.calculateAtrSeries(c1h, 10), prev != null ? prev.supertrend1hDir() : null);
        SupertrendResult st4h = supertrendResolver.computeFromAtrSeries(
            c4h, technicalSeries.calculateAtrSeries(c4h, 10), prev != null ? prev.supertrend4hDir() : null);
        SupertrendResult st1d = supertrendResolver.computeFromAtrSeries(
            c1d, technicalSeries.calculateAtrSeries(c1d, 10), prev != null ? prev.supertrend1dDir() : null);
        SupertrendResult st1w = supertrendResolver.computeFromAtrSeries(
            c1w, technicalSeries.calculateAtrSeries(c1w, 10), prev != null ? prev.supertrend1wDir() : null);

        // Attention Volume
        AttentionVolumeResult att = attentionCalc.calculate(closes1d);

        // MACD(12,26,9)
        MacdValues macd = technicalSeries.calculateLatestMacd(c1d, 12, 26, 9);
        SignedDirection macdStatus = macdClassifier.classify(
            macd.macdLine(), macd.signalLine(), prev != null ? prev.macdStatus() : null);

        // Bollinger(20, 2.0)
        BollingerSeriesResult bb = technicalSeries.calculateBollingerSeries(c1d, 20, BB_MULTIPLIER);
        BollingerPositions bbPos = bbClassifier.classify(
            asset.currentPriceUsd(), bb.latestUpper(), bb.latestLower());

        // SMA / EMA alignment
        BigDecimal sma9 = technicalSeries.calculateLatestSma(c1d, 9);
        BigDecimal sma12 = technicalSeries.calculateLatestSma(c1d, 12);
        BigDecimal sma26 = technicalSeries.calculateLatestSma(c1d, 26);
        BigDecimal sma50 = technicalSeries.calculateLatestSma(c1d, 50);
        BigDecimal sma100 = technicalSeries.calculateLatestSma(c1d, 100);

        BigDecimal ema9 = technicalSeries.calculateLatestEma(c1d, 9);
        BigDecimal ema12 = technicalSeries.calculateLatestEma(c1d, 12);
        BigDecimal ema26 = technicalSeries.calculateLatestEma(c1d, 26);
        BigDecimal ema50 = technicalSeries.calculateLatestEma(c1d, 50);
        BigDecimal ema100 = technicalSeries.calculateLatestEma(c1d, 100);

        RelativePosition sma9Vs12 = maClassifier.compareFastVsSlow(sma9, sma12);
        RelativePosition sma9Vs26 = maClassifier.compareFastVsSlow(sma9, sma26);
        RelativePosition sma9Vs50 = maClassifier.compareFastVsSlow(sma9, sma50);
        RelativePosition sma9Vs100 = maClassifier.compareFastVsSlow(sma9, sma100);

        RelativePosition ema9Vs12 = maClassifier.compareFastVsSlow(ema9, ema12);
        RelativePosition ema9Vs26 = maClassifier.compareFastVsSlow(ema9, ema26);
        RelativePosition ema9Vs50 = maClassifier.compareFastVsSlow(ema9, ema50);
        RelativePosition ema9Vs100 = maClassifier.compareFastVsSlow(ema9, ema100);

        RelativePosition ema9Vs261h = maClassifier.compareFastVsSlow(
            technicalSeries.calculateLatestEma(c1h, 9), technicalSeries.calculateLatestEma(c1h, 26));
        RelativePosition ema12Vs501h = maClassifier.compareFastVsSlow(
            technicalSeries.calculateLatestEma(c1h, 12), technicalSeries.calculateLatestEma(c1h, 50));
        RelativePosition ema9Vs264h = maClassifier.compareFastVsSlow(
            technicalSeries.calculateLatestEma(c4h, 9), technicalSeries.calculateLatestEma(c4h, 26));
        RelativePosition ema12Vs504h = maClassifier.compareFastVsSlow(
            technicalSeries.calculateLatestEma(c4h, 12), technicalSeries.calculateLatestEma(c4h, 50));
        RelativePosition ema12Vs501d = maClassifier.compareFastVsSlow(ema12, ema50);

        // Multi-horizon Trends & Transitions
        TrendLevel trend1h = trendClassifier.classify1h(ema9Vs261h, ema12Vs501h, st1h.direction(), rsi1hRes.latestRsi());
        TrendLevel trendShort = trendClassifier.classifyShortTerm(ema9Vs264h, ema12Vs504h, st4h.direction(), rsi4hRes.latestRsi());
        TrendLevel trendMedium = trendClassifier.classifyMediumTerm(ema12Vs501d, st1d.direction(), macdStatus, rsi1dRes.latestRsi());
        TrendLevel trendLong = trendClassifier.classifyLongTerm(ema9Vs100, st1w.direction(), rsi1wRes.latestRsi(), perf3m);

        TrendLevel prev1h = resolvePreviousTrend(sym, prev != null ? prev.trend1h() : null, asOf.minus(Duration.ofHours(24)), "1h");
        TrendLevel prevShort = resolvePreviousTrend(sym, prev != null ? prev.trendShortTerm() : null, asOf.minus(Duration.ofHours(24)), "short");
        TrendLevel prevMedium = resolvePreviousTrend(sym, prev != null ? prev.trendMediumTerm() : null, asOf.minus(Duration.ofDays(7)), "medium");
        TrendLevel prevLong = resolvePreviousTrend(sym, prev != null ? prev.trendLongTerm() : null, asOf.minus(Duration.ofDays(30)), "long");

        // Classic Daily Pivot Points from latest closed UTC daily candle
        OhlcvCandle prevClosedDaily = findLastClosedCandle(c1d);
        ClassicPivotLevels pivots = pivotCalc.calculate(prevClosedDaily);

        int decimalPlaces = pivots != null
            ? precisionPolicy.resolveDecimalPlaces(
                asset.currentPriceUsd(),
                pivots.support3(), pivots.support2(), pivots.support1(),
                pivots.pivotPoint(),
                pivots.resistance1(), pivots.resistance2(), pivots.resistance3()
            )
            : precisionPolicy.resolveDecimalPlaces(asset.currentPriceUsd());

        RadarFreshnessStatus status = quoteFresh ? RadarFreshnessStatus.FRESH : RadarFreshnessStatus.STALE;
        Instant effectiveAsOf = quoteFresh ? asOf : asset.quoteAsOf();

        return new AssetTechnicalSnapshot(
            sym, cycleId, asset.name(), asset.isStablecoin(), asset.marketCapRank(),
            asset.currentPriceUsd(), asset.marketCapUsd(), asset.volume24hUsd(),
            decimalPlaces, status, effectiveAsOf,
            btcRel1h, btcRel1d, btcRel7d, btcRel30d, btcRel120d,
            chg1h, chg4h, perf1d, perf1w, perf1m, perf3m, perf6m, perf1y,
            trend1h, prev1h, trendClassifier.composeTransitionCode(prev1h, trend1h),
            trendShort, trendMedium, trendLong,
            prevShort, prevMedium, prevLong,
            trendClassifier.composeTransitionCode(prevShort, trendShort),
            trendClassifier.composeTransitionCode(prevMedium, trendMedium),
            trendClassifier.composeTransitionCode(prevLong, trendLong),
            rsi1hRes.latestRsi(), rsi1hRes.latestRsiMa(),
            rsi4hRes.latestRsi(), rsi4hRes.latestRsiMa(),
            rsi1dRes.latestRsi(), rsi1dRes.latestRsiMa(),
            rsi1wRes.latestRsi(), rsi1wRes.latestRsiMa(),
            rsi1hZone, rsi4hZone, rsi1dZone, rsi1wZone,
            stoch.fastValue(), stoch.slowValue(), stoch.fastStatus(), stoch.slowStatus(),
            st1h.direction(), st4h.direction(), st1d.direction(), st1w.direction(),
            st1h.flipPrice(), st4h.flipPrice(), st1d.flipPrice(), st1w.flipPrice(),
            att.dailySignedChangePct(), att.dailyAbsChangePct(), att.avg10dAbsChangePct(),
            att.ratio(), att.triggered(), att.direction(),
            macd.macdLine(), macd.signalLine(), macd.histogram(), macdStatus,
            bb.latestUpper(), bb.latestMiddle(), bb.latestLower(),
            bbPos.upperPosition(), bbPos.lowerPosition(),
            sma9Vs12, sma9Vs26, sma9Vs50, sma9Vs100,
            ema9Vs12, ema9Vs26, ema9Vs50, ema9Vs100,
            ema12Vs501h, ema12Vs504h, ema12Vs501d,
            pivots != null ? pivots.pivotPoint() : null,
            pivots != null ? pivots.support1() : null,
            pivots != null ? pivots.support2() : null,
            pivots != null ? pivots.support3() : null,
            pivots != null ? pivots.resistance1() : null,
            pivots != null ? pivots.resistance2() : null,
            pivots != null ? pivots.resistance3() : null
        );
    }

    private TrendLevel resolvePreviousTrend(String symbol, TrendLevel fallbackPrev, Instant cutoff, String horizon) {
        Optional<IndicatorHistoryRecord> hist = snapshotRepository.findLatestHistoryBefore(symbol, cutoff);
        if (hist.isPresent()) {
            IndicatorHistoryRecord r = hist.get();
            TrendLevel fromHist = switch (horizon) {
                case "1h" -> r.trend1h();
                case "short" -> r.trendShortTerm();
                case "medium" -> r.trendMediumTerm();
                case "long" -> r.trendLongTerm();
                default -> null;
            };
            if (fromHist != null) {
                return fromHist;
            }
        }
        return fallbackPrev;
    }

    private OhlcvCandle findLastClosedCandle(List<OhlcvCandle> candlesAsc) {
        for (int i = candlesAsc.size() - 1; i >= 0; i--) {
            if (candlesAsc.get(i).closed()) {
                return candlesAsc.get(i);
            }
        }
        return candlesAsc.isEmpty() ? null : candlesAsc.get(candlesAsc.size() - 1);
    }

    private List<OhlcvCandle> buildSyntheticStableCandles(RadarAsset asset, Instant now) {
        BigDecimal px = asset.currentPriceUsd();
        Instant dayOpen = now.truncatedTo(ChronoUnit.DAYS);
        Instant hourOpen = now.truncatedTo(ChronoUnit.HOURS);
        return List.of(
            new OhlcvCandle(
                asset.symbol(), RadarTimeframe.H1, hourOpen, hourOpen.plus(RadarTimeframe.H1.duration()),
                px, px, px, px, BigDecimal.ZERO, asset.volume24hUsd(), false, "SYNTHETIC_STABLE", now
            ),
            new OhlcvCandle(
                asset.symbol(), RadarTimeframe.D1, dayOpen, dayOpen.plus(RadarTimeframe.D1.duration()),
                px, px, px, px, BigDecimal.ZERO, asset.volume24hUsd(), false, "SYNTHETIC_STABLE", now
            )
        );
    }

    private <T> T safeCall(java.util.function.Supplier<T> supplier, T fallback) {
        try {
            T val = supplier.get();
            return val != null ? val : fallback;
        } catch (RuntimeException ex) {
            log.warn("Upstream fetch degraded: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
            return fallback;
        }
    }

    private void evictCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }
}
