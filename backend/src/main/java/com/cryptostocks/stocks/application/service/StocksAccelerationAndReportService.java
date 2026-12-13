package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.AccelerationCardEntity;
import com.cryptostocks.stocks.adapter.out.persistence.AccelerationCardRepository;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportEntity;
import com.cryptostocks.stocks.adapter.out.persistence.DailyReportRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsRepository;
import com.cryptostocks.stocks.application.port.in.StocksIntelligenceUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.FreshnessView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.MacroIndexView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.AccelerationStage;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MacroIndexCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.UsMarketHoliday;
import com.cryptostocks.stocks.domain.service.UsMarketCalendar;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StocksAccelerationAndReportService implements StocksIntelligenceUseCase {

    private final AccelerationCardRepository accelerationRepository;
    private final DailyReportRepository reportRepository;
    private final StockInstrumentRepository instrumentRepository;
    private final StockNewsRepository newsRepository;
    private final UsMarketCalendar marketCalendar;
    private final TextSanitizerPort textSanitizer;
    private final StocksReadModelSupport support;
    private final Clock clock;

    public StocksAccelerationAndReportService(
        AccelerationCardRepository accelerationRepository,
        DailyReportRepository reportRepository,
        StockInstrumentRepository instrumentRepository,
        StockNewsRepository newsRepository,
        UsMarketCalendar marketCalendar,
        TextSanitizerPort textSanitizer,
        StocksReadModelSupport support,
        Clock clock
    ) {
        this.accelerationRepository = accelerationRepository;
        this.reportRepository = reportRepository;
        this.instrumentRepository = instrumentRepository;
        this.newsRepository = newsRepository;
        this.marketCalendar = marketCalendar;
        this.textSanitizer = textSanitizer;
        this.support = support;
        this.clock = clock;
    }

    @Override
    public AccelerationPageResult getAccelerationCards(
        String stage,
        Integer minScore,
        SectorCode sector,
        String q,
        int page,
        int size
    ) {
        AccelerationStage parsedStage = parseStage(stage);
        Short minScoreShort = minScore != null ? minScore.shortValue() : null;
        String cleanQ = cleanOptional(q, 80);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));

        Optional<LocalDate> latestDateOpt = accelerationRepository.findLatestCalculationDate();
        if (latestDateOpt.isEmpty()) {
            return new AccelerationPageResult(
                StocksConstants.NON_ADVISORY_DISCLAIMER_PT,
                List.of(),
                safePage,
                safeSize,
                0,
                0,
                support.loadFreshness("ACCELERATION", CadenceTier.INTRADAY_15M)
            );
        }

        Page<AccelerationCardEntity> result = accelerationRepository.findLatestFiltered(
            latestDateOpt.get(), parsedStage, minScoreShort, sector, cleanQ, PageRequest.of(safePage, safeSize)
        );
        Map<String, StockInstrumentEntity> instMap = result.isEmpty()
            ? Map.of()
            : instrumentRepository.findByTickerIn(
                result.getContent().stream().map(AccelerationCardEntity::getTicker).distinct().toList()
            ).stream().collect(Collectors.toMap(StockInstrumentEntity::getTicker, Function.identity()));

        List<UUID> allNewsIds = result.getContent().stream()
            .flatMap(c -> c.getLinkedNewsIds().stream())
            .map(this::safeUuid)
            .filter(u -> u != null)
            .distinct()
            .toList();
        Map<UUID, StockNewsView> newsById = allNewsIds.isEmpty()
            ? Map.of()
            : support.toNewsViews(newsRepository.findByIdIn(allNewsIds)).stream()
                .collect(Collectors.toMap(StockNewsView::id, Function.identity()));

        List<AccelerationCardView> cards = result.getContent().stream()
            .map(card -> toCardView(card, instMap.get(card.getTicker()), newsById))
            .toList();

        return new AccelerationPageResult(
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT,
            cards,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("ACCELERATION", CadenceTier.INTRADAY_15M)
        );
    }

    @Override
    @Cacheable(
        cacheNames = "stocks:reports",
        key = "(#editionType == null ? 'ALL' : #editionType) + ':' + #dateFrom + ':' + #dateTo + ':' + #page + ':' + #size"
    )
    public ReportsPageResult listReports(
        String editionType,
        LocalDate dateFrom,
        LocalDate dateTo,
        int page,
        int size
    ) {
        ReportEditionType parsedEdition = parseEdition(editionType);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));

        Page<DailyReportEntity> result = reportRepository.findFiltered(
            parsedEdition, dateFrom, dateTo, PageRequest.of(safePage, safeSize)
        );
        Optional<DailyReportEntity> latestOpt = reportRepository.findFirstByOrderByTradingDateDescGeneratedAtUtcDesc();

        Instant now = Instant.now(clock);
        LocalDate todayNy = now.atZone(StocksConstants.NY_ZONE).toLocalDate();
        Map<LocalDate, UsMarketHoliday> holidays = support.loadHolidayMap();
        boolean tradingToday = marketCalendar.isTradingDay(todayNy, holidays);
        Instant nextExpected = marketCalendar.nextExpectedReportPublicationUtc(now, holidays);
        String nonTradingNotice = tradingToday
            ? null
            : "Mercado americano fechado hoje (fim de semana/feriado oficial). Exibindo a edição mais recente do último dia útil; próxima publicação prevista no próximo pregão às 07:50 BRT.";

        MarketCalendarContextView calContext = new MarketCalendarContextView(
            tradingToday,
            latestOpt.map(DailyReportEntity::getTradingDate).orElse(null),
            nextExpected,
            nonTradingNotice
        );

        DailyReportDetailView latestDetail = latestOpt.map(this::toReportDetail).orElse(null);
        List<DailyReportSummaryView> summaries = result.getContent().stream().map(this::toReportSummary).toList();

        return new ReportsPageResult(
            calContext,
            latestDetail,
            StocksConstants.NON_ADVISORY_DISCLAIMER_PT,
            summaries,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("REPORTS", CadenceTier.WEEKDAY_TWICE)
        );
    }

    @Override
    public DailyReportDetailView getReportById(UUID id) {
        DailyReportEntity entity = reportRepository.findById(id)
            .orElseThrow(() -> StocksDomainException.notFound("Relatório diário não encontrado."));
        return toReportDetail(entity);
    }

    @Override
    public SubviewsStatusResult getSubviewsStatus() {
        List<FreshnessView> subviews = new ArrayList<>(support.loadAllFreshnessMap().values());
        return new SubviewsStatusResult(Instant.now(clock), List.copyOf(subviews));
    }

    private AccelerationCardView toCardView(
        AccelerationCardEntity c,
        StockInstrumentEntity inst,
        Map<UUID, StockNewsView> newsById
    ) {
        Map<String, Integer> comps = c.getComponentScores();
        ScoreBreakdownView breakdown = new ScoreBreakdownView(
            comps.getOrDefault("momentumPts", 0),
            comps.getOrDefault("rsiZonePts", 0),
            comps.getOrDefault("highProximityPts", 0),
            comps.getOrDefault("relativeVolumePts", 0),
            comps.getOrDefault("catalystPts", 0)
        );
        Map<String, String> km = c.getKeyMetrics();
        AccelerationKeyMetricsView keyMetrics = new AccelerationKeyMetricsView(
            parseDec(km.get("priceUsd")),
            parseDec(km.get("dailyChangePct")),
            parseDec(km.get("rsi14")),
            parseDec(km.get("distanceFromHighPct")),
            parseDec(km.get("relativeVolumeRatio"))
        );
        List<StockNewsView> news = c.getLinkedNewsIds().stream()
            .map(this::safeUuid)
            .filter(id -> id != null && newsById.containsKey(id))
            .map(newsById::get)
            .toList();

        return new AccelerationCardView(
            c.getId(),
            c.getTicker(),
            inst != null ? inst.getCompanyName() : c.getTicker(),
            inst != null ? inst.getSectorNamePt() : SectorCode.INFORMATION_TECHNOLOGY.displayNamePt(),
            c.getCalculationDate(),
            c.getScore(),
            c.getStage(),
            c.getStageColor(),
            c.getStage().labelPt(),
            c.getExplanationPtBr(),
            c.getGenerationSource(),
            breakdown,
            keyMetrics,
            news,
            c.getNonAdvisoryDisclaimer()
        );
    }

    private DailyReportSummaryView toReportSummary(DailyReportEntity e) {
        return new DailyReportSummaryView(
            e.getId(),
            e.getTradingDate(),
            e.getEditionType(),
            e.getEditionType().labelPt(),
            e.getGeneratedAtUtc(),
            StocksConstants.DISPLAY_TIMEZONE,
            e.getTitlePtBr(),
            e.getGenerationSource()
        );
    }

    private DailyReportDetailView toReportDetail(DailyReportEntity e) {
        List<MacroIndexView> indicators = e.getMarketIndicators().stream()
            .map(m -> new MacroIndexView(
                MacroIndexCode.valueOf(m.indexCode()),
                m.displayName(),
                new BigDecimal(m.currentValue()),
                new BigDecimal(m.dailyChangePct()),
                m.unitCurrency(),
                MarketSessionState.valueOf(m.marketStatus()),
                Instant.parse(m.referenceAsOfUtc())
            ))
            .toList();
        List<ReportStockHighlightView> highlights = e.getStockHighlights().stream()
            .map(h -> new ReportStockHighlightView(
                h.ticker(),
                h.companyName(),
                new BigDecimal(h.dailyChangePct()),
                h.contextPtBr()
            ))
            .toList();

        return new DailyReportDetailView(
            toReportSummary(e),
            e.getExecutiveSummaryPtBr(),
            indicators,
            highlights,
            e.getNonAdvisoryDisclaimer()
        );
    }

    private AccelerationStage parseStage(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return AccelerationStage.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Estágio de aceleração inválido: " + raw);
        }
    }

    private ReportEditionType parseEdition(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return ReportEditionType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Tipo de edição de relatório inválido: " + raw);
        }
    }

    private String cleanOptional(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = textSanitizer.toStrictPlainText(raw, maxLen);
        return cleaned.isBlank() ? null : cleaned;
    }

    private UUID safeUuid(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private BigDecimal parseDec(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
