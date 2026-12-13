package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

/**
 * Strictly parameterized Market Screener query repository guaranteeing NULLS LAST
 * across 100% of allowlisted sort fields in both ASC and DESC directions (FR-011, G4).
 */
@Repository
public class MarketScreenerQueryRepository {

    private final EntityManager entityManager;

    public MarketScreenerQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public record MarketScreenerCriteria(
        String search,
        SectorCode sector,
        BigDecimal peMin,
        BigDecimal peMax,
        BigDecimal roeMin,
        BigDecimal roeMax,
        BigDecimal rsiMin,
        BigDecimal rsiMax,
        BigDecimal dailyChangeMin,
        BigDecimal dailyChangeMax,
        BigDecimal distanceFromHighMin,
        BigDecimal distanceFromHighMax,
        Integer daysToEarningsMax,
        String allowlistedJpqlOrderExpr,
        boolean ascending,
        int page,
        int size
    ) {
    }

    public record MarketScreenerRow(
        StockInstrumentEntity instrument,
        StockQuoteSnapshotEntity quote
    ) {
    }

    public record MarketScreenerPage(
        List<MarketScreenerRow> rows,
        long totalElements
    ) {
    }

    public MarketScreenerPage search(MarketScreenerCriteria criteria) {
        StringBuilder where = new StringBuilder(" WHERE i.active = true AND i.top200 = true ");
        Map<String, Object> params = new LinkedHashMap<>();

        if (criteria.search() != null && !criteria.search().isBlank()) {
            where.append(" AND (UPPER(i.ticker) LIKE :searchUpper OR LOWER(i.companyName) LIKE :searchLower) ");
            params.put("searchUpper", "%" + criteria.search().trim().toUpperCase() + "%");
            params.put("searchLower", "%" + criteria.search().trim().toLowerCase() + "%");
        }
        if (criteria.sector() != null) {
            where.append(" AND i.sectorCode = :sector ");
            params.put("sector", criteria.sector());
        }
        if (criteria.peMin() != null) {
            where.append(" AND q.peRatio >= :peMin ");
            params.put("peMin", criteria.peMin());
        }
        if (criteria.peMax() != null) {
            where.append(" AND q.peRatio <= :peMax ");
            params.put("peMax", criteria.peMax());
        }
        if (criteria.roeMin() != null) {
            where.append(" AND q.roePct >= :roeMin ");
            params.put("roeMin", criteria.roeMin());
        }
        if (criteria.roeMax() != null) {
            where.append(" AND q.roePct <= :roeMax ");
            params.put("roeMax", criteria.roeMax());
        }
        if (criteria.rsiMin() != null) {
            where.append(" AND q.rsi14 >= :rsiMin ");
            params.put("rsiMin", criteria.rsiMin());
        }
        if (criteria.rsiMax() != null) {
            where.append(" AND q.rsi14 <= :rsiMax ");
            params.put("rsiMax", criteria.rsiMax());
        }
        if (criteria.dailyChangeMin() != null) {
            where.append(" AND q.dailyChangePct >= :dailyChangeMin ");
            params.put("dailyChangeMin", criteria.dailyChangeMin());
        }
        if (criteria.dailyChangeMax() != null) {
            where.append(" AND q.dailyChangePct <= :dailyChangeMax ");
            params.put("dailyChangeMax", criteria.dailyChangeMax());
        }
        if (criteria.distanceFromHighMin() != null) {
            where.append(" AND q.distanceFromHighPct >= :distanceFromHighMin ");
            params.put("distanceFromHighMin", criteria.distanceFromHighMin());
        }
        if (criteria.distanceFromHighMax() != null) {
            where.append(" AND q.distanceFromHighPct <= :distanceFromHighMax ");
            params.put("distanceFromHighMax", criteria.distanceFromHighMax());
        }
        if (criteria.daysToEarningsMax() != null) {
            where.append(" AND q.daysToNextEarnings <= :daysToEarningsMax ");
            params.put("daysToEarningsMax", criteria.daysToEarningsMax());
        }

        String fromJoin = " FROM StockInstrumentEntity i JOIN StockQuoteSnapshotEntity q ON q.ticker = i.ticker ";

        TypedQuery<Long> countQuery = entityManager.createQuery("SELECT COUNT(i.ticker)" + fromJoin + where, Long.class);
        params.forEach(countQuery::setParameter);
        long total = countQuery.getSingleResult();

        String direction = criteria.ascending() ? "ASC" : "DESC";
        // Deterministic NULLS LAST enforced across all sort expressions (FR-011)
        String orderBy = " ORDER BY CASE WHEN " + criteria.allowlistedJpqlOrderExpr() + " IS NULL THEN 1 ELSE 0 END ASC, "
            + criteria.allowlistedJpqlOrderExpr() + " " + direction + ", i.ticker ASC ";

        TypedQuery<Object[]> dataQuery = entityManager.createQuery(
            "SELECT i, q" + fromJoin + where + orderBy,
            Object[].class
        );
        params.forEach(dataQuery::setParameter);
        dataQuery.setFirstResult(Math.max(0, criteria.page()) * Math.max(1, criteria.size()));
        dataQuery.setMaxResults(Math.max(1, criteria.size()));

        List<Object[]> raw = dataQuery.getResultList();
        List<MarketScreenerRow> rows = new ArrayList<>(raw.size());
        for (Object[] tuple : raw) {
            rows.add(new MarketScreenerRow((StockInstrumentEntity) tuple[0], (StockQuoteSnapshotEntity) tuple[1]));
        }
        return new MarketScreenerPage(rows, total);
    }
}
