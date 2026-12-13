package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.GenerationSource;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReportEditionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "st_daily_report")
public class DailyReportEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "trading_date", nullable = false)
    private LocalDate tradingDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "edition_type", nullable = false, length = 16)
    private ReportEditionType editionType;

    @Column(name = "generated_at_utc", nullable = false)
    private Instant generatedAtUtc;

    @Column(name = "title_pt_br", nullable = false, length = 220)
    private String titlePtBr;

    @Column(name = "executive_summary_pt_br", nullable = false, columnDefinition = "text")
    private String executiveSummaryPtBr;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "market_indicators_json", nullable = false, columnDefinition = "jsonb")
    private List<MacroIndicatorJson> marketIndicators = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stock_highlights_json", nullable = false, columnDefinition = "jsonb")
    private List<StockHighlightJson> stockHighlights = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "generation_source", nullable = false, length = 24)
    private GenerationSource generationSource;

    @Column(name = "non_advisory_disclaimer", nullable = false, columnDefinition = "text")
    private String nonAdvisoryDisclaimer;

    protected DailyReportEntity() {
    }

    public DailyReportEntity(
        UUID id,
        LocalDate tradingDate,
        ReportEditionType editionType,
        Instant generatedAtUtc,
        String titlePtBr,
        String executiveSummaryPtBr,
        List<MacroIndicatorJson> marketIndicators,
        List<StockHighlightJson> stockHighlights,
        GenerationSource generationSource,
        String nonAdvisoryDisclaimer
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.tradingDate = tradingDate;
        this.editionType = editionType;
        this.generatedAtUtc = generatedAtUtc;
        this.titlePtBr = titlePtBr;
        this.executiveSummaryPtBr = executiveSummaryPtBr;
        this.marketIndicators = marketIndicators == null ? new ArrayList<>() : new ArrayList<>(marketIndicators);
        this.stockHighlights = stockHighlights == null ? new ArrayList<>() : new ArrayList<>(stockHighlights);
        this.generationSource = generationSource;
        this.nonAdvisoryDisclaimer = nonAdvisoryDisclaimer;
    }

    public UUID getId() { return id; }
    public LocalDate getTradingDate() { return tradingDate; }
    public ReportEditionType getEditionType() { return editionType; }
    public Instant getGeneratedAtUtc() { return generatedAtUtc; }
    public String getTitlePtBr() { return titlePtBr; }
    public String getExecutiveSummaryPtBr() { return executiveSummaryPtBr; }
    public List<MacroIndicatorJson> getMarketIndicators() { return marketIndicators; }
    public List<StockHighlightJson> getStockHighlights() { return stockHighlights; }
    public GenerationSource getGenerationSource() { return generationSource; }
    public String getNonAdvisoryDisclaimer() { return nonAdvisoryDisclaimer; }

    public record MacroIndicatorJson(
        String indexCode,
        String displayName,
        String currentValue,
        String dailyChangePct,
        String unitCurrency,
        String marketStatus,
        String referenceAsOfUtc
    ) {
    }

    public record StockHighlightJson(
        String ticker,
        String companyName,
        String dailyChangePct,
        String contextPtBr
    ) {
    }
}
