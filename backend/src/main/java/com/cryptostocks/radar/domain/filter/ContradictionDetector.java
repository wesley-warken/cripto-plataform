package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.FilterValueType;
import com.cryptostocks.radar.domain.model.FilterAst.ResolvedCondition;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure domain detector for mutually exclusive AND filter conditions (US1 Scenario 4):
 * - Numeric bounds: e.g., x >= 10 AND x < 0, or x > 5 AND x <= 5, or x == 10 AND x > 10
 * - Boolean contradictions: x == true AND x == false
 * - Enum disjoint sets: x EQ ALTA AND x EQ BAIXA, or x IN [ALTA] AND x IN [BAIXA].
 */
public final class ContradictionDetector {

    public boolean hasContradiction(List<ResolvedCondition> conditions) {
        if (conditions == null || conditions.size() < 2) {
            return false;
        }
        Map<String, List<ResolvedCondition>> byField = new HashMap<>();
        for (ResolvedCondition c : conditions) {
            byField.computeIfAbsent(c.field().apiName(), _ -> new java.util.ArrayList<>()).add(c);
        }

        for (List<ResolvedCondition> fieldConds : byField.values()) {
            if (fieldConds.size() < 2) {
                continue;
            }
            FilterValueType type = fieldConds.get(0).field().valueType();
            if (type == FilterValueType.NUMERIC && isNumericContradiction(fieldConds)) {
                return true;
            }
            if (type == FilterValueType.BOOLEAN && isBooleanContradiction(fieldConds)) {
                return true;
            }
            if (type == FilterValueType.ENUM && isEnumContradiction(fieldConds)) {
                return true;
            }
        }
        return false;
    }

    private boolean isNumericContradiction(List<ResolvedCondition> conds) {
        BigDecimal lower = null;
        boolean lowerInclusive = true;
        BigDecimal upper = null;
        boolean upperInclusive = true;

        for (ResolvedCondition c : conds) {
            BigDecimal val = c.numericValue();
            if (val == null) {
                continue;
            }
            switch (c.operator()) {
                case EQ -> {
                    if (lower == null || val.compareTo(lower) > 0) {
                        lower = val;
                        lowerInclusive = true;
                    } else if (val.compareTo(lower) == 0 && !lowerInclusive) {
                        return true;
                    }
                    if (upper == null || val.compareTo(upper) < 0) {
                        upper = val;
                        upperInclusive = true;
                    } else if (val.compareTo(upper) == 0 && !upperInclusive) {
                        return true;
                    }
                }
                case GT -> {
                    if (lower == null || val.compareTo(lower) >= 0) {
                        lower = val;
                        lowerInclusive = false;
                    }
                }
                case GTE -> {
                    if (lower == null || val.compareTo(lower) > 0) {
                        lower = val;
                        lowerInclusive = true;
                    }
                }
                case LT -> {
                    if (upper == null || val.compareTo(upper) <= 0) {
                        upper = val;
                        upperInclusive = false;
                    }
                }
                case LTE -> {
                    if (upper == null || val.compareTo(upper) < 0) {
                        upper = val;
                        upperInclusive = true;
                    }
                }
                case IN -> {
                    // Not used for numeric fields
                }
            }
        }

        if (lower != null && upper != null) {
            int cmp = lower.compareTo(upper);
            if (cmp > 0) {
                return true;
            }
            if (cmp == 0 && (!lowerInclusive || !upperInclusive)) {
                return true;
            }
        }
        return false;
    }

    private boolean isBooleanContradiction(List<ResolvedCondition> conds) {
        Boolean seen = null;
        for (ResolvedCondition c : conds) {
            if (c.booleanValue() != null) {
                if (seen != null && !seen.equals(c.booleanValue())) {
                    return true;
                }
                seen = c.booleanValue();
            }
        }
        return false;
    }

    private boolean isEnumContradiction(List<ResolvedCondition> conds) {
        Set<String> intersection = null;
        for (ResolvedCondition c : conds) {
            if (c.operator() == FilterOperator.EQ || c.operator() == FilterOperator.IN) {
                Set<String> current = new HashSet<>(c.enumValues());
                if (intersection == null) {
                    intersection = current;
                } else {
                    intersection.retainAll(current);
                    if (intersection.isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
