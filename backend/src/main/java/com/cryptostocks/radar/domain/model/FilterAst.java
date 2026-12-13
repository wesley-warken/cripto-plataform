package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.filter.RadarFilterField;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Validated, SQL-injection-proof AST representing a composable AND radar screening query.
 */
public record FilterAst(
    RadarViewKey viewKey,
    List<ResolvedCondition> conditions,
    boolean favoritesOnly,
    String sanitizedSearch,
    SortSpec sortSpec,
    int page,
    int size,
    MovingAverageType maType,
    boolean onlyTriggered,
    boolean contradictory
) {
    public FilterAst {
        Objects.requireNonNull(viewKey, "viewKey must not be null");
        Objects.requireNonNull(sortSpec, "sortSpec must not be null");
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
    }

    public record ResolvedCondition(
        RadarFilterField field,
        FilterOperator operator,
        BigDecimal numericValue,
        Boolean booleanValue,
        List<String> enumValues
    ) {
        public ResolvedCondition {
            Objects.requireNonNull(field, "field must not be null");
            Objects.requireNonNull(operator, "operator must not be null");
            enumValues = enumValues == null ? List.of() : List.copyOf(enumValues);
        }
    }

    public record SortSpec(
        RadarFilterField field,
        boolean ascending
    ) {
        public SortSpec {
            Objects.requireNonNull(field, "field must not be null");
        }
    }
}
