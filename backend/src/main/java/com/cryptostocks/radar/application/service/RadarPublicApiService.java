package com.cryptostocks.radar.application.service;

import com.cryptostocks.radar.api.CryptoAssetSummaryView;
import com.cryptostocks.radar.api.CryptoMarketDataPort;
import com.cryptostocks.radar.api.CryptoQuoteView;
import com.cryptostocks.radar.api.OhlcvCandleView;
import com.cryptostocks.radar.api.RadarAssetSnapshotView;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarInlineChartView;
import com.cryptostocks.radar.api.RadarInlineChartView.InlineChartCandleView;
import com.cryptostocks.radar.api.RadarInlineChartView.InlineChartRsiPointView;
import com.cryptostocks.radar.api.RadarMacroIndicatorView;
import com.cryptostocks.radar.api.RadarMacroSummaryView;
import com.cryptostocks.radar.api.RadarSnapshotQueryPort;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase;
import com.cryptostocks.radar.application.port.in.GetInlineChartUseCase.InlineChartResult;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase;
import com.cryptostocks.radar.application.port.in.GetMacroHeaderUseCase.MacroHeaderResult;
import com.cryptostocks.radar.application.port.out.OhlcvRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.model.RadarAsset;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.PlatformException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public Spring Modulith API implementation exposing {@link CryptoMarketDataPort} and
 * {@link RadarSnapshotQueryPort} for 001 portfolio, 003 monitor, 005 bubble, and 006 technicalanalysis.
 */
@Service
@Transactional(readOnly = true)
public class RadarPublicApiService implements CryptoMarketDataPort, RadarSnapshotQueryPort {

    private final RadarSnapshotRepositoryPort snapshotRepository;
    private final OhlcvRepositoryPort ohlcvRepository;
    private final GetMacroHeaderUseCase macroHeaderUseCase;
    private final GetInlineChartUseCase inlineChartUseCase;

    public RadarPublicApiService(
        RadarSnapshotRepositoryPort snapshotRepository,
        OhlcvRepositoryPort ohlcvRepository,
        GetMacroHeaderUseCase macroHeaderUseCase,
        GetInlineChartUseCase inlineChartUseCase
    ) {
        this.snapshotRepository = snapshotRepository;
        this.ohlcvRepository = ohlcvRepository;
        this.macroHeaderUseCase = macroHeaderUseCase;
        this.inlineChartUseCase = inlineChartUseCase;
    }

    @Override
    public List<CryptoQuoteView> getCurrentQuotes(Collection<String> symbols) {
        if (symbols == null || symbols.isEmpty()) {
            return List.of();
        }
        Map<String, AssetTechnicalSnapshot> snapBySym = new LinkedHashMap<>();
        for (AssetTechnicalSnapshot s : snapshotRepository.findSnapshotsBySymbols(symbols)) {
            snapBySym.put(s.symbol(), s);
        }
        return snapshotRepository.findAssetsBySymbols(symbols).stream()
            .map(a -> toQuoteView(a, snapBySym.get(a.symbol())))
            .toList();
    }

    @Override
    public List<CryptoQuoteView> getTop250Quotes() {
        Map<String, AssetTechnicalSnapshot> snapBySym = new LinkedHashMap<>();
        for (AssetTechnicalSnapshot s : snapshotRepository.findAllSnapshots()) {
            snapBySym.put(s.symbol(), s);
        }
        return snapshotRepository.findTop250Assets().stream()
            .map(a -> toQuoteView(a, snapBySym.get(a.symbol())))
            .toList();
    }

    @Override
    public List<CryptoAssetSummaryView> getMonitoredUniverse() {
        return snapshotRepository.findTop250Assets().stream()
            .map(a -> new CryptoAssetSummaryView(
                a.symbol(), a.name(), a.isStablecoin(), a.marketCapRank(), a.priceDecimalPlaces()
            ))
            .toList();
    }

    @Override
    public List<OhlcvCandleView> getOhlcvCandles(String symbol, RadarTimeframe timeframe, int limit) {
        return ohlcvRepository.findLatestCandlesAsc(symbol, timeframe, limit).stream()
            .map(this::toOhlcvView)
            .toList();
    }

    @Override
    public Map<String, List<OhlcvCandleView>> getLatestDailyCandlesBatch(int limitPerAsset) {
        List<String> symbols = snapshotRepository.findTop250Assets().stream()
            .map(RadarAsset::symbol)
            .toList();
        Map<String, List<OhlcvCandle>> raw = ohlcvRepository.findLatestDailyCandlesBatchAsc(symbols, limitPerAsset);
        Map<String, List<OhlcvCandleView>> result = new LinkedHashMap<>(raw.size());
        raw.forEach((sym, list) -> result.put(sym, list.stream().map(this::toOhlcvView).toList()));
        return Map.copyOf(result);
    }

    @Override
    public Optional<CryptoQuoteView> findQuoteBySymbol(String symbol) {
        return snapshotRepository.findAssetBySymbol(symbol)
            .map(a -> toQuoteView(a, snapshotRepository.findSnapshotBySymbol(a.symbol()).orElse(null)));
    }

    @Override
    public List<RadarAssetSnapshotView> findAllCurrentSnapshots() {
        return snapshotRepository.findAllSnapshots().stream()
            .map(this::toSnapshotView)
            .toList();
    }

    @Override
    public Optional<RadarAssetSnapshotView> findCurrentSnapshotBySymbol(String symbol) {
        return snapshotRepository.findSnapshotBySymbol(symbol).map(this::toSnapshotView);
    }

    @Override
    public List<RadarAssetSnapshotView> findCurrentSnapshotsBySymbols(Collection<String> symbols) {
        return snapshotRepository.findSnapshotsBySymbols(symbols).stream()
            .map(this::toSnapshotView)
            .toList();
    }

    @Override
    public RadarMacroSummaryView getCurrentMacroSummary() {
        MacroHeaderResult header = macroHeaderUseCase.getMacroHeader();
        List<RadarMacroIndicatorView> views = header.indicators().stream()
            .map(m -> new RadarMacroIndicatorView(
                m.indicatorKey(),
                m.displayLabel(),
                m.numericValue(),
                m.unit(),
                m.classification(),
                m.changePct24h(),
                m.status(),
                m.isStale(),
                m.sourceProvider(),
                m.sourceAsOf()
            ))
            .toList();
        return new RadarMacroSummaryView(views, header.asOf());
    }

    @Override
    public Optional<RadarInlineChartView> findInlineChartData(
        String symbol,
        RadarTimeframe timeframe,
        CurrencyCode currency,
        int limit
    ) {
        try {
            InlineChartResult r = inlineChartUseCase.getInlineChart(symbol, timeframe, List.of(), currency, limit);
            return Optional.of(new RadarInlineChartView(
                r.symbol(),
                r.name(),
                r.rank(),
                r.timeframe(),
                r.currency(),
                r.priceDecimalPlaces(),
                r.candles().stream()
                    .map(c -> new InlineChartCandleView(c.openTime(), c.open(), c.high(), c.low(), c.close(), c.volume()))
                    .toList(),
                r.rsiSeries().stream()
                    .map(p -> new InlineChartRsiPointView(p.time(), p.rsi(), p.rsiMa()))
                    .toList(),
                r.dataStatus(),
                r.stale(),
                r.asOf()
            ));
        } catch (PlatformException ex) {
            if (ex.httpStatus() == 404) {
                return Optional.empty();
            }
            throw ex;
        }
    }

    private CryptoQuoteView toQuoteView(RadarAsset asset, AssetTechnicalSnapshot snap) {
        return new CryptoQuoteView(
            asset.symbol(),
            asset.name(),
            asset.isStablecoin(),
            asset.marketCapRank(),
            asset.currentPriceUsd(),
            asset.marketCapUsd(),
            asset.volume24hUsd(),
            snap != null ? snap.priceChange1hPct() : null,
            asset.priceChangePct24h() != null ? asset.priceChangePct24h() : (snap != null ? snap.perf1d() : null),
            snap != null ? snap.perf1w() : null,
            snap != null ? snap.perf1m() : null,
            asset.priceDecimalPlaces(),
            snap != null ? snap.dataStatus() : RadarFreshnessStatus.FRESH,
            asset.quoteAsOf()
        );
    }

    private OhlcvCandleView toOhlcvView(OhlcvCandle c) {
        return new OhlcvCandleView(
            c.openTime(),
            c.closeTime(),
            c.openPrice(),
            c.highPrice(),
            c.lowPrice(),
            c.closePrice(),
            c.volumeBase(),
            c.volumeQuoteUsd(),
            c.closed()
        );
    }

    private RadarAssetSnapshotView toSnapshotView(AssetTechnicalSnapshot s) {
        return new RadarAssetSnapshotView(
            s.symbol(), s.name(), s.isStablecoin(), s.marketCapRank(),
            s.currentPriceUsd(), s.marketCapUsd(), s.volume24hUsd(),
            s.priceDecimalPlaces(), s.dataStatus(), s.asOf(),
            s.btcRel1h(), s.btcRel1d(), s.btcRel7d(), s.btcRel30d(), s.btcRel120d(),
            s.priceChange1hPct(), s.priceChange4hPct(),
            s.perf1d(), s.perf1w(), s.perf1m(), s.perf3m(), s.perf6m(), s.perf1y(),
            nameOrNull(s.trend1h()), s.trend1hTransition(),
            nameOrNull(s.trendShortTerm()), nameOrNull(s.trendMediumTerm()), nameOrNull(s.trendLongTerm()),
            s.trendShortTransition(), s.trendMediumTransition(), s.trendLongTransition(),
            s.rsi1h(), s.rsiMa1h(), s.rsi4h(), s.rsiMa4h(), s.rsi1d(), s.rsiMa1d(), s.rsi1w(), s.rsiMa1w(),
            nameOrNull(s.rsi1hZone()), nameOrNull(s.rsi4hZone()), nameOrNull(s.rsi1dZone()), nameOrNull(s.rsi1wZone()),
            s.stochFastValue(), nameOrNull(s.stochFastStatus()), s.stochSlowValue(), nameOrNull(s.stochSlowStatus()),
            nameOrNull(s.supertrend1hDir()), s.supertrend1hFlipPrice(),
            nameOrNull(s.supertrend4hDir()), s.supertrend4hFlipPrice(),
            nameOrNull(s.supertrend1dDir()), s.supertrend1dFlipPrice(),
            nameOrNull(s.supertrend1wDir()), s.supertrend1wFlipPrice(),
            s.dailySignedChangePct(), s.avg10dAbsChangePct(), s.attentionVolumeRatio(),
            s.attentionVolumeTriggered(), nameOrNull(s.attentionVolumeDirection()),
            s.macdLine(), s.macdSignalLine(), nameOrNull(s.macdStatus()),
            s.bbUpperPrice(), s.bbMiddlePrice(), s.bbLowerPrice(),
            nameOrNull(s.bbUpperPosition()), nameOrNull(s.bbLowerPosition()),
            nameOrNull(s.sma9Vs12()), nameOrNull(s.sma9Vs26()), nameOrNull(s.sma9Vs50()), nameOrNull(s.sma9Vs100()),
            nameOrNull(s.ema9Vs12()), nameOrNull(s.ema9Vs26()), nameOrNull(s.ema9Vs50()), nameOrNull(s.ema9Vs100()),
            nameOrNull(s.ema12Vs501h()), nameOrNull(s.ema12Vs504h()), nameOrNull(s.ema12Vs501d()),
            s.pivotPoint(), s.support1(), s.support2(), s.support3(),
            s.resistance1(), s.resistance2(), s.resistance3()
        );
    }

    private static String nameOrNull(Enum<?> value) {
        return value != null ? value.name() : null;
    }
}
