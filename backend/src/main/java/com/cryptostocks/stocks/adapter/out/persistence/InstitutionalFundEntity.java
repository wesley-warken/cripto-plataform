package com.cryptostocks.stocks.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "st_institutional_fund")
public class InstitutionalFundEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "cik", nullable = false, unique = true, length = 10)
    private String cik;

    @Column(name = "fund_name", nullable = false, length = 180)
    private String fundName;

    @Column(name = "manager_name", length = 160)
    private String managerName;

    @Column(name = "report_quarter", nullable = false, length = 10)
    private String reportQuarter;

    @Column(name = "quarter_end_date", nullable = false)
    private LocalDate quarterEndDate;

    @Column(name = "filing_date", nullable = false)
    private LocalDate filingDate;

    @Column(name = "quarterly_return_pct", precision = 10, scale = 4)
    private BigDecimal quarterlyReturnPct;

    @Column(name = "total_equity_value_usd", nullable = false, precision = 28, scale = 8)
    private BigDecimal totalEquityValueUsd;

    @Column(name = "total_positions_count", nullable = false)
    private int totalPositionsCount;

    @Column(name = "new_entries_count", nullable = false)
    private int newEntriesCount;

    @Column(name = "increased_count", nullable = false)
    private int increasedCount;

    @Column(name = "reduced_or_exited_count", nullable = false)
    private int reducedOrExitedCount;

    @Column(name = "lag_disclosure_notice", nullable = false, columnDefinition = "text")
    private String lagDisclosureNotice;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InstitutionalFundEntity() {
    }

    public InstitutionalFundEntity(
        UUID id,
        String cik,
        String fundName,
        String managerName,
        String reportQuarter,
        LocalDate quarterEndDate,
        LocalDate filingDate,
        BigDecimal quarterlyReturnPct,
        BigDecimal totalEquityValueUsd,
        int totalPositionsCount,
        int newEntriesCount,
        int increasedCount,
        int reducedOrExitedCount,
        String lagDisclosureNotice,
        Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.cik = cik;
        this.fundName = fundName;
        this.managerName = managerName;
        this.reportQuarter = reportQuarter;
        this.quarterEndDate = quarterEndDate;
        this.filingDate = filingDate;
        this.quarterlyReturnPct = quarterlyReturnPct;
        this.totalEquityValueUsd = totalEquityValueUsd;
        this.totalPositionsCount = totalPositionsCount;
        this.newEntriesCount = newEntriesCount;
        this.increasedCount = increasedCount;
        this.reducedOrExitedCount = reducedOrExitedCount;
        this.lagDisclosureNotice = lagDisclosureNotice;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getCik() { return cik; }
    public String getFundName() { return fundName; }
    public String getManagerName() { return managerName; }
    public String getReportQuarter() { return reportQuarter; }
    public LocalDate getQuarterEndDate() { return quarterEndDate; }
    public LocalDate getFilingDate() { return filingDate; }
    public BigDecimal getQuarterlyReturnPct() { return quarterlyReturnPct; }
    public BigDecimal getTotalEquityValueUsd() { return totalEquityValueUsd; }
    public int getTotalPositionsCount() { return totalPositionsCount; }
    public int getNewEntriesCount() { return newEntriesCount; }
    public int getIncreasedCount() { return increasedCount; }
    public int getReducedOrExitedCount() { return reducedOrExitedCount; }
    public String getLagDisclosureNotice() { return lagDisclosureNotice; }
    public Instant getUpdatedAt() { return updatedAt; }
}
