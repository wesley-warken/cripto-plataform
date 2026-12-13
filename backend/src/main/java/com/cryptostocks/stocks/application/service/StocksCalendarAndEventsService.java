package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.EarningsEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EarningsEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EconomicEventRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsEntity;
import com.cryptostocks.stocks.adapter.out.persistence.StockNewsRepository;
import com.cryptostocks.stocks.application.port.in.StocksEventsUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EarningsEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.EconomicEventView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.StockNewsView;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsHorizon;
import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StocksCalendarAndEventsService implements StocksEventsUseCase {

    private final EarningsEventRepository earningsRepository;
    private final StockNewsRepository newsRepository;
    private final EconomicEventRepository economicRepository;
    private final StockInstrumentRepository instrumentRepository;
    private final TextSanitizerPort textSanitizer;
    private final StocksReadModelSupport support;
    private final Clock clock;

    public StocksCalendarAndEventsService(
        EarningsEventRepository earningsRepository,
        StockNewsRepository newsRepository,
        EconomicEventRepository economicRepository,
        StockInstrumentRepository instrumentRepository,
        TextSanitizerPort textSanitizer,
        StocksReadModelSupport support,
        Clock clock
    ) {
        this.earningsRepository = earningsRepository;
        this.newsRepository = newsRepository;
        this.economicRepository = economicRepository;
        this.instrumentRepository = instrumentRepository;
        this.textSanitizer = textSanitizer;
        this.support = support;
        this.clock = clock;
    }

    @Override
    public EarningsPageResult getEarnings(EarningsHorizon horizon, String status, String search, int page, int size) {
        EarningsHorizon effectiveHorizon = horizon != null ? horizon : EarningsHorizon.TODAY;
        LocalDate todayNy = LocalDate.now(clock.withZone(StocksConstants.NY_ZONE));
        LocalDate fromDate = switch (effectiveHorizon) {
            case TODAY, NEXT_7_DAYS, NEXT_30_DAYS -> todayNy;
            case ALL -> null;
        };
        LocalDate toDate = switch (effectiveHorizon) {
            case TODAY -> todayNy;
            case NEXT_7_DAYS -> todayNy.plusDays(7);
            case NEXT_30_DAYS -> todayNy.plusDays(30);
            case ALL -> null;
        };
        EarningsStatus statusEnum = parseEarningsStatus(status);
        String cleanSearch = cleanOptional(search, 80);

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<EarningsEventEntity> result = earningsRepository.findFiltered(
            fromDate, toDate, statusEnum, cleanSearch, PageRequest.of(safePage, safeSize)
        );
        Map<String, String> companyNames = result.isEmpty()
            ? Map.of()
            : support.companyNameMap(instrumentRepository.findByTickerIn(
                result.getContent().stream().map(EarningsEventEntity::getTicker).distinct().toList()
            ));

        List<EarningsEventView> views = result.getContent().stream()
            .map(e -> support.toEarningsView(e, companyNames))
            .toList();

        return new EarningsPageResult(
            effectiveHorizon,
            views,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("EARNINGS", CadenceTier.DAILY)
        );
    }

    @Override
    public NewsPageResult getNews(String q, String ticker, int page, int size) {
        String cleanQ = cleanOptional(q, 80);
        String cleanTicker = cleanOptional(ticker, 12);
        if (cleanTicker != null) {
            cleanTicker = cleanTicker.toUpperCase(Locale.ROOT);
            if (!StocksConstants.TICKER_PATTERN.matcher(cleanTicker).matches()) {
                throw StocksDomainException.badRequest("Ticker inválido no filtro de notícias.");
            }
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<StockNewsEntity> result = newsRepository.findFiltered(cleanTicker, cleanQ, PageRequest.of(safePage, safeSize));
        List<StockNewsView> views = support.toNewsViews(result.getContent());

        return new NewsPageResult(
            views,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("NEWS", CadenceTier.INTRADAY_15M)
        );
    }

    @Override
    public EconomicCalendarResult getEconomicCalendar(
        LocalDate date,
        LocalDate dateFrom,
        LocalDate dateTo,
        List<Integer> importance
    ) {
        LocalDate todayBrt = LocalDate.now(clock.withZone(StocksConstants.BRT_ZONE));
        LocalDate effectiveFrom;
        LocalDate effectiveTo;
        if (date != null) {
            effectiveFrom = date;
            effectiveTo = date;
        } else {
            effectiveFrom = dateFrom != null ? dateFrom : todayBrt;
            effectiveTo = dateTo != null ? dateTo : effectiveFrom;
        }
        if (effectiveTo.isBefore(effectiveFrom)) {
            throw StocksDomainException.badRequest("dateTo não pode ser anterior a dateFrom.");
        }

        List<EconomicEventEntity> entities;
        if (importance != null && !importance.isEmpty()) {
            List<Short> levels = importance.stream()
                .filter(v -> v != null && v >= 1 && v <= 3)
                .map(Integer::shortValue)
                .distinct()
                .toList();
            entities = levels.isEmpty()
                ? economicRepository.findInDateRange(effectiveFrom, effectiveTo)
                : economicRepository.findInDateRangeAndImportance(effectiveFrom, effectiveTo, levels);
        } else {
            entities = economicRepository.findInDateRange(effectiveFrom, effectiveTo);
        }

        List<EconomicEventView> views = entities.stream().map(support::toEconomicView).toList();
        String emptyMsg = views.isEmpty()
            ? "Nenhum evento macroeconômico dos EUA programado para o período selecionado."
            : null;

        return new EconomicCalendarResult(
            StocksConstants.DISPLAY_TIMEZONE,
            views,
            emptyMsg,
            support.loadFreshness("ECONOMIC_CALENDAR", CadenceTier.DAILY)
        );
    }

    private EarningsStatus parseEarningsStatus(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return EarningsStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Status de balanço inválido: " + raw);
        }
    }

    private String cleanOptional(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = textSanitizer.toStrictPlainText(raw, maxLen);
        return cleaned.isBlank() ? null : cleaned;
    }
}
