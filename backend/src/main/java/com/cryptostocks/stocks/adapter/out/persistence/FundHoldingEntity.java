package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.HoldingChangeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "st_fund_holding")
public class FundHoldingEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "fund_id", nullable = false)
    private UUID fundId;

    @Column(name = "report_quarter", nullable = false, length = 10)
    private String reportQuarter;

    @Column(name = "ticker", length = 16)
    private String ticker;

    @Column(name = "cusip", nullable = false, length = 9)
    private String cusip;

    @Column(name = "issuer_name", nullable = false, length = 180)
    private String issuerName;

    @Column(name = "portfolio_weight_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal portfolioWeightPct;

    @Column(name = "position_value_usd", nullable = false, precision = 28, scale = 8)
    private BigDecimal positionValueUsd;

    @Column(name = "shares_held", nullable = false, precision = 20, scale = 8)
    private BigDecimal sharesHeld;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false, length = 16)
    private HoldingChangeType changeType;

    @Column(name = "shares_change_pct", precision = 10, scale = 4)
    private BigDecimal sharesChangePct;

    @Column(name = "period_performance_pct", precision = 10, scale = 4)
    private BigDecimal periodPerformancePct;

    protected FundHoldingEntity() {
    }

    public FundHoldingEntity(
        UUID id,
        UUID fundId,
        String reportQuarter,
        String ticker,
        String cusip,
        String issuerName,
        BigDecimal portfolioWeightPct,
        BigDecimal positionValueUsd,
        BigDecimal sharesHeld,
        HoldingChangeType changeType,
        BigDecimal sharesChangePct,
        BigDecimal periodPerformancePct
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.fundId = fundId;
        this.reportQuarter = reportQuarter;
        this.ticker = ticker;
        this.cusip = cusip;
        this.issuerName = issuerName;
        this.portfolioWeightPct = portfolioWeightPct;
        this.positionValueUsd = positionValueUsd;
        this.sharesHeld = sharesHeld;
        this.changeType = changeType;
        this.sharesChangePct = sharesChangePct;
        this.periodPerformancePct = periodPerformancePct;
    }

    public UUID getId() { return id; }
    public UUID getFundId() { return fundId; }
    public String getReportQuarter() { return reportQuarter; }
    public String getTicker() { return ticker; }
    public String getCusip() { return cusip; }
    public String getIssuerName() { return issuerName; }
    public BigDecimal getPortfolioWeightPct() { return portfolioWeightPct; }
    public BigDecimal getPositionValueUsd() { return positionValueUsd; }
    public BigDecimal getSharesHeld() { return sharesHeld; }
    public HoldingChangeType getChangeType() { return changeType; }
    public BigDecimal getSharesChangePct() { return sharesChangePct; }
    public BigDecimal getPeriodPerformancePct() { return periodPerformancePct; }
}
