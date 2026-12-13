package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.EarningsStatus;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReactionReferenceType;
import com.cryptostocks.stocks.domain.model.StocksEnums.ReleaseSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "st_earnings_event")
public class EarningsEventEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "fiscal_quarter", nullable = false, length = 16)
    private String fiscalQuarter;

    @Column(name = "fiscal_year", nullable = false)
    private short fiscalYear;

    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    @Column(name = "scheduled_at_utc")
    private Instant scheduledAtUtc;

    @Enumerated(EnumType.STRING)
    @Column(name = "release_session", nullable = false, length = 8)
    private ReleaseSession releaseSession;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private EarningsStatus status;

    @Column(name = "eps_estimate", precision = 20, scale = 8)
    private BigDecimal epsEstimate;

    @Column(name = "eps_actual", precision = 20, scale = 8)
    private BigDecimal epsActual;

    @Column(name = "eps_surprise_pct", precision = 10, scale = 4)
    private BigDecimal epsSurprisePct;

    @Column(name = "revenue_estimate_usd", precision = 28, scale = 8)
    private BigDecimal revenueEstimateUsd;

    @Column(name = "revenue_actual_usd", precision = 28, scale = 8)
    private BigDecimal revenueActualUsd;

    @Column(name = "revenue_surprise_pct", precision = 10, scale = 4)
    private BigDecimal revenueSurprisePct;

    @Column(name = "pre_release_close_usd", precision = 20, scale = 8)
    private BigDecimal preReleaseCloseUsd;

    @Column(name = "post_release_price_usd", precision = 20, scale = 8)
    private BigDecimal postReleasePriceUsd;

    @Column(name = "price_reaction_pct", precision = 10, scale = 4)
    private BigDecimal priceReactionPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "reaction_reference_type", nullable = false, length = 16)
    private ReactionReferenceType reactionReferenceType;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EarningsEventEntity() {
    }

    public EarningsEventEntity(
        UUID id,
        String ticker,
        String fiscalQuarter,
        short fiscalYear,
        LocalDate reportDate,
        Instant scheduledAtUtc,
        ReleaseSession releaseSession,
        EarningsStatus status,
        BigDecimal epsEstimate,
        BigDecimal epsActual,
        BigDecimal epsSurprisePct,
        BigDecimal revenueEstimateUsd,
        BigDecimal revenueActualUsd,
        BigDecimal revenueSurprisePct,
        BigDecimal preReleaseCloseUsd,
        BigDecimal postReleasePriceUsd,
        BigDecimal priceReactionPct,
        ReactionReferenceType reactionReferenceType,
        Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.ticker = ticker;
        this.fiscalQuarter = fiscalQuarter;
        this.fiscalYear = fiscalYear;
        this.reportDate = reportDate;
        this.scheduledAtUtc = scheduledAtUtc;
        this.releaseSession = releaseSession;
        this.status = status;
        this.epsEstimate = epsEstimate;
        this.epsActual = epsActual;
        this.epsSurprisePct = epsSurprisePct;
        this.revenueEstimateUsd = revenueEstimateUsd;
        this.revenueActualUsd = revenueActualUsd;
        this.revenueSurprisePct = revenueSurprisePct;
        this.preReleaseCloseUsd = preReleaseCloseUsd;
        this.postReleasePriceUsd = postReleasePriceUsd;
        this.priceReactionPct = priceReactionPct;
        this.reactionReferenceType = reactionReferenceType;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getTicker() { return ticker; }
    public String getFiscalQuarter() { return fiscalQuarter; }
    public short getFiscalYear() { return fiscalYear; }
    public LocalDate getReportDate() { return reportDate; }
    public Instant getScheduledAtUtc() { return scheduledAtUtc; }
    public ReleaseSession getReleaseSession() { return releaseSession; }
    public EarningsStatus getStatus() { return status; }
    public BigDecimal getEpsEstimate() { return epsEstimate; }
    public BigDecimal getEpsActual() { return epsActual; }
    public BigDecimal getEpsSurprisePct() { return epsSurprisePct; }
    public BigDecimal getRevenueEstimateUsd() { return revenueEstimateUsd; }
    public BigDecimal getRevenueActualUsd() { return revenueActualUsd; }
    public BigDecimal getRevenueSurprisePct() { return revenueSurprisePct; }
    public BigDecimal getPreReleaseCloseUsd() { return preReleaseCloseUsd; }
    public BigDecimal getPostReleasePriceUsd() { return postReleasePriceUsd; }
    public BigDecimal getPriceReactionPct() { return priceReactionPct; }
    public ReactionReferenceType getReactionReferenceType() { return reactionReferenceType; }
    public Instant getUpdatedAt() { return updatedAt; }
}
