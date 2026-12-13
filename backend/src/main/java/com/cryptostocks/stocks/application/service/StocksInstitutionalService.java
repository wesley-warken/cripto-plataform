package com.cryptostocks.stocks.application.service;

import com.cryptostocks.shared.port.TextSanitizerPort;
import com.cryptostocks.stocks.adapter.out.persistence.DividendEntity;
import com.cryptostocks.stocks.adapter.out.persistence.DividendRepository;
import com.cryptostocks.stocks.adapter.out.persistence.EtfConstituentEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EtfConstituentRepository;
import com.cryptostocks.stocks.adapter.out.persistence.EtfEntity;
import com.cryptostocks.stocks.adapter.out.persistence.EtfRepository;
import com.cryptostocks.stocks.adapter.out.persistence.FundHoldingEntity;
import com.cryptostocks.stocks.adapter.out.persistence.FundHoldingRepository;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeEntity;
import com.cryptostocks.stocks.adapter.out.persistence.InsiderTradeRepository;
import com.cryptostocks.stocks.adapter.out.persistence.InstitutionalFundEntity;
import com.cryptostocks.stocks.adapter.out.persistence.InstitutionalFundRepository;
import com.cryptostocks.stocks.adapter.out.persistence.StockInstrumentRepository;
import com.cryptostocks.stocks.application.port.in.StocksInstitutionalUseCase;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.DividendItemView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InsiderTradeView;
import com.cryptostocks.stocks.application.port.in.StocksUseCaseModels.InstitutionalFundSummaryView;
import com.cryptostocks.stocks.domain.model.StocksConstants;
import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.cryptostocks.stocks.domain.model.StocksEnums.CadenceTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.EtfCategory;
import com.cryptostocks.stocks.domain.model.StocksEnums.HoldingChangeType;
import com.cryptostocks.stocks.domain.model.StocksEnums.InsiderTransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StocksInstitutionalService implements StocksInstitutionalUseCase {

    private static final Map<String, String> INSIDER_SORT_ALLOWLIST = Map.of(
        "transactionDate", "transactionDate",
        "totalValueUsd", "totalValueUsd",
        "sharesQuantity", "sharesQuantity"
    );

    private static final Map<String, String> DIVIDEND_SORT_ALLOWLIST = Map.of(
        "annualizedYieldPct", "annualizedYieldPct",
        "amountPerShareUsd", "amountPerShareUsd",
        "exDividendDate", "exDividendDate",
        "paymentDate", "paymentDate"
    );

    private final InsiderTradeRepository insiderRepository;
    private final InstitutionalFundRepository fundRepository;
    private final FundHoldingRepository holdingRepository;
    private final EtfRepository etfRepository;
    private final EtfConstituentRepository etfConstituentRepository;
    private final DividendRepository dividendRepository;
    private final StockInstrumentRepository instrumentRepository;
    private final TextSanitizerPort textSanitizer;
    private final StocksReadModelSupport support;

    public StocksInstitutionalService(
        InsiderTradeRepository insiderRepository,
        InstitutionalFundRepository fundRepository,
        FundHoldingRepository holdingRepository,
        EtfRepository etfRepository,
        EtfConstituentRepository etfConstituentRepository,
        DividendRepository dividendRepository,
        StockInstrumentRepository instrumentRepository,
        TextSanitizerPort textSanitizer,
        StocksReadModelSupport support
    ) {
        this.insiderRepository = insiderRepository;
        this.fundRepository = fundRepository;
        this.holdingRepository = holdingRepository;
        this.etfRepository = etfRepository;
        this.etfConstituentRepository = etfConstituentRepository;
        this.dividendRepository = dividendRepository;
        this.instrumentRepository = instrumentRepository;
        this.textSanitizer = textSanitizer;
        this.support = support;
    }

    @Override
    public InsidersPageResult getInsiders(
        String q,
        String ticker,
        String transactionType,
        LocalDate dateFrom,
        LocalDate dateTo,
        String sort,
        int page,
        int size
    ) {
        String cleanQ = cleanOptional(q, 80);
        String cleanTicker = cleanTickerOptional(ticker);
        InsiderTransactionType txType = parseTransactionType(transactionType);
        Sort resolvedSort = parseAllowlistedSort(sort, INSIDER_SORT_ALLOWLIST, Sort.by(Sort.Order.desc("transactionDate")));

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<InsiderTradeEntity> result = insiderRepository.findFiltered(
            cleanTicker, txType, dateFrom, dateTo, cleanQ, PageRequest.of(safePage, safeSize, resolvedSort)
        );
        Map<String, String> companyNames = result.isEmpty()
            ? Map.of()
            : support.companyNameMap(instrumentRepository.findByTickerIn(
                result.getContent().stream().map(InsiderTradeEntity::getTicker).distinct().toList()
            ));

        List<InsiderTradeView> items = result.getContent().stream()
            .map(t -> support.toInsiderView(t, companyNames))
            .toList();

        return new InsidersPageResult(
            items,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("INSIDERS", CadenceTier.DAILY)
        );
    }

    @Override
    @Cacheable(cacheNames = "stocks:funds", key = "(#q == null ? '' : #q) + ':' + #page + ':' + #size")
    public FundsPageResult listFunds(String q, int page, int size) {
        String cleanQ = cleanOptional(q, 80);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<InstitutionalFundEntity> result = fundRepository.findFiltered(cleanQ, PageRequest.of(safePage, safeSize));
        List<InstitutionalFundSummaryView> items = result.getContent().stream()
            .map(support::toFundSummaryView)
            .toList();

        return new FundsPageResult(
            StocksConstants.FORM_13F_LAG_DISCLOSURE_PT,
            items,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("FUNDS", CadenceTier.QUARTERLY_13F)
        );
    }

    @Override
    public FundHoldingsResult getFundHoldings(UUID fundId, String changeType, String q, int page, int size) {
        InstitutionalFundEntity fund = fundRepository.findById(fundId)
            .orElseThrow(() -> StocksDomainException.notFound("Fundo institucional não encontrado."));
        HoldingChangeType parsedChange = parseHoldingChangeType(changeType);
        String cleanQ = cleanOptional(q, 80);

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<FundHoldingEntity> holdings = holdingRepository.findByFundFiltered(
            fundId, parsedChange, cleanQ, PageRequest.of(safePage, safeSize)
        );

        List<FundHoldingItemView> items = holdings.getContent().stream()
            .map(h -> new FundHoldingItemView(
                h.getTicker(),
                h.getIssuerName(),
                h.getCusip(),
                h.getPortfolioWeightPct(),
                h.getPositionValueUsd(),
                h.getSharesHeld(),
                h.getChangeType().name(),
                h.getSharesChangePct(),
                h.getPeriodPerformancePct()
            ))
            .toList();

        return new FundHoldingsResult(
            support.toFundSummaryView(fund),
            items,
            safePage,
            safeSize,
            holdings.getTotalElements(),
            holdings.getTotalPages(),
            support.loadFreshness("FUNDS", CadenceTier.QUARTERLY_13F)
        );
    }

    @Override
    @Cacheable(cacheNames = "stocks:etfs", key = "(#category == null ? 'ALL' : #category) + ':' + (#q == null ? '' : #q) + ':' + #page + ':' + #size")
    public EtfsPageResult listEtfs(String category, String q, int page, int size) {
        EtfCategory parsedCategory = parseEtfCategory(category);
        String cleanQ = cleanOptional(q, 80);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<EtfEntity> result = etfRepository.findFiltered(parsedCategory, cleanQ, PageRequest.of(safePage, safeSize));
        List<EtfSummaryView> items = result.getContent().stream().map(this::toEtfSummary).toList();

        return new EtfsPageResult(
            items,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("ETFS", CadenceTier.INTRADAY_15M)
        );
    }

    @Override
    public EtfConstituentsResult getEtfConstituents(String ticker, String q, int page, int size) {
        String cleanTicker = cleanTickerRequired(ticker);
        EtfEntity etf = etfRepository.findById(cleanTicker)
            .orElseThrow(() -> StocksDomainException.notFound("ETF " + cleanTicker + " não encontrado."));
        String cleanQ = cleanOptional(q, 80);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));

        Page<EtfConstituentEntity> result = etfConstituentRepository.findByEtfFiltered(
            cleanTicker, cleanQ, PageRequest.of(safePage, safeSize)
        );
        List<EtfConstituentView> items = result.getContent().stream()
            .map(c -> new EtfConstituentView(
                c.getConstituentTicker(),
                c.getConstituentName(),
                c.getWeightPct(),
                c.getSharesHeld(),
                c.getAsOfDate()
            ))
            .toList();

        return new EtfConstituentsResult(
            toEtfSummary(etf),
            items,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("ETFS", CadenceTier.INTRADAY_15M)
        );
    }

    @Override
    @Cacheable(
        cacheNames = "stocks:dividends",
        key = "(#q == null ? '' : #q) + ':' + (#minYield == null ? '' : #minYield.toPlainString()) + ':' + #dateFrom + ':' + #dateTo + ':' + #sort + ':' + #page + ':' + #size"
    )
    public DividendsPageResult getDividends(
        String q,
        BigDecimal minYield,
        LocalDate dateFrom,
        LocalDate dateTo,
        String sort,
        int page,
        int size
    ) {
        String cleanQ = cleanOptional(q, 80);
        Sort resolvedSort = parseAllowlistedSort(
            sort,
            DIVIDEND_SORT_ALLOWLIST,
            Sort.by(Sort.Order.desc("annualizedYieldPct").nullsLast())
        );

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(200, size));
        Page<DividendEntity> result = dividendRepository.findFiltered(
            cleanQ, minYield, dateFrom, dateTo, PageRequest.of(safePage, safeSize, resolvedSort)
        );
        Map<String, String> companyNames = result.isEmpty()
            ? Map.of()
            : support.companyNameMap(instrumentRepository.findByTickerIn(
                result.getContent().stream().map(DividendEntity::getTicker).distinct().toList()
            ));

        List<DividendItemView> items = result.getContent().stream()
            .map(d -> support.toDividendView(d, companyNames))
            .toList();

        return new DividendsPageResult(
            items,
            safePage,
            safeSize,
            result.getTotalElements(),
            result.getTotalPages(),
            support.loadFreshness("DIVIDENDS", CadenceTier.DAILY)
        );
    }

    private EtfSummaryView toEtfSummary(EtfEntity e) {
        return new EtfSummaryView(
            e.getTicker(),
            e.getName(),
            e.getCategory().name(),
            e.getThemeLabelPt(),
            e.getPriceUsd(),
            e.getDailyChangePct(),
            e.getAumUsd(),
            e.getExpenseRatioPct(),
            e.getDividendYieldPct(),
            e.getConstituentsCount()
        );
    }

    private Sort parseAllowlistedSort(String rawSort, Map<String, String> allowlist, Sort defaultSort) {
        if (rawSort == null || rawSort.isBlank()) {
            return defaultSort;
        }
        String trimmed = rawSort.trim();
        String[] parts = trimmed.split(",", -1);
        if (parts.length != 2) {
            throw StocksDomainException.invalidSortField(trimmed);
        }
        String property = allowlist.get(parts[0].trim());
        if (property == null) {
            throw StocksDomainException.invalidSortField(trimmed);
        }
        String dir = parts[1].trim().toLowerCase(Locale.ROOT);
        if ("asc".equals(dir)) {
            return Sort.by(Sort.Order.asc(property).nullsLast());
        }
        if ("desc".equals(dir)) {
            return Sort.by(Sort.Order.desc(property).nullsLast());
        }
        throw StocksDomainException.invalidSortField(trimmed);
    }

    private InsiderTransactionType parseTransactionType(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return InsiderTransactionType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Tipo de transação inválido: " + raw);
        }
    }

    private HoldingChangeType parseHoldingChangeType(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return HoldingChangeType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Tipo de movimentação 13F inválido: " + raw);
        }
    }

    private EtfCategory parseEtfCategory(String raw) {
        if (raw == null || raw.isBlank() || "ALL".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        try {
            return EtfCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw StocksDomainException.badRequest("Categoria de ETF inválida: " + raw);
        }
    }

    private String cleanOptional(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = textSanitizer.toStrictPlainText(raw, maxLen);
        return cleaned.isBlank() ? null : cleaned;
    }

    private String cleanTickerOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!StocksConstants.TICKER_PATTERN.matcher(normalized).matches()) {
            throw StocksDomainException.badRequest("Ticker inválido: " + raw);
        }
        return normalized;
    }

    private String cleanTickerRequired(String raw) {
        String normalized = cleanTickerOptional(raw);
        if (normalized == null) {
            throw StocksDomainException.badRequest("Ticker é obrigatório.");
        }
        return normalized;
    }
}
