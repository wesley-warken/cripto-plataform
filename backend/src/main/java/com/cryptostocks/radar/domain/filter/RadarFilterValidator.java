package com.cryptostocks.radar.domain.filter;

import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.radar.domain.model.FilterAst.ResolvedCondition;
import com.cryptostocks.radar.domain.model.FilterAst.SortSpec;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure domain validator compiling raw query conditions and canonical {@code <field>,<asc|desc>} sort
 * into a strictly allowlisted {@link FilterAst}. Rejects SQLi payloads, unknown fields, cross-view
 * fields, incompatible operators, and invalid enum tokens with {@link RadarFilterValidationException}.
 */
public final class RadarFilterValidator {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final int MAX_CONDITIONS = 20;
    private static final int MAX_IN_VALUES = 20;
    private static final Pattern TRANSITION_PATTERN = Pattern.compile("^[A-Z_]{3,40}$");

    private final ContradictionDetector contradictionDetector = new ContradictionDetector();

    public record RawCondition(String field, FilterOperator operator, Object value) {}

    public FilterAst validateAndCompile(
        RadarViewKey viewKey,
        List<RawCondition> rawConditions,
        boolean favoritesOnly,
        String sanitizedSearch,
        String rawSort,
        int page,
        int size,
        MovingAverageType maType,
        boolean onlyTriggered,
        BigDecimal usdPerRequestedCurrencyRate
    ) {
        if (page < 0) {
            throw new RadarFilterValidationException("page", "O parâmetro page deve ser >= 0.", String.valueOf(page));
        }
        if (size < 1 || size > 250) {
            throw new RadarFilterValidationException("size", "O parâmetro size deve estar entre 1 e 250.", String.valueOf(size));
        }

        List<RawCondition> safeRaw = rawConditions == null ? List.of() : rawConditions;
        if (safeRaw.size() > MAX_CONDITIONS) {
            throw new RadarFilterValidationException(
                "conditions",
                "Número máximo de condições encadeadas (20) excedido.",
                String.valueOf(safeRaw.size())
            );
        }

        BigDecimal rateToUsd = (usdPerRequestedCurrencyRate != null && usdPerRequestedCurrencyRate.signum() > 0)
            ? usdPerRequestedCurrencyRate
            : BigDecimal.ONE;

        List<ResolvedCondition> resolved = new ArrayList<>(safeRaw.size());
        for (int i = 0; i < safeRaw.size(); i++) {
            RawCondition rc = safeRaw.get(i);
            if (rc == null) {
                throw new RadarFilterValidationException("conditions[" + i + "]", "Condição nula não é permitida.", null);
            }
            resolved.add(validateCondition(viewKey, rc, i, rateToUsd));
        }

        SortSpec sortSpec = validateSort(viewKey, rawSort);
        boolean contradictory = contradictionDetector.hasContradiction(resolved);

        return new FilterAst(
            viewKey,
            resolved,
            favoritesOnly,
            sanitizedSearch,
            sortSpec,
            page,
            size,
            maType != null ? maType : MovingAverageType.EMA,
            onlyTriggered,
            contradictory
        );
    }

    private ResolvedCondition validateCondition(
        RadarViewKey viewKey,
        RawCondition rc,
        int index,
        BigDecimal rateToUsd
    ) {
        String fieldPath = "conditions[" + index + "].field";
        if (rc.field() == null || rc.field().isBlank()) {
            throw new RadarFilterValidationException(fieldPath, "Campo de filtro obrigatório.", rc.field());
        }
        RadarFilterField field = RadarFilterFieldRegistry.find(viewKey, rc.field())
            .orElseThrow(() -> new RadarFilterValidationException(
                fieldPath,
                "Campo não permitido na whitelist da visão " + viewKey.slug() + ".",
                rc.field()
            ));
        if (!field.filterable()) {
            throw new RadarFilterValidationException(
                fieldPath,
                "O campo informado não suporta filtragem nesta visão.",
                rc.field()
            );
        }
        if (rc.operator() == null || !field.allowedOperators().contains(rc.operator())) {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].operator",
                "Operador não permitido para o campo " + field.apiName() + ".",
                rc.operator() != null ? rc.operator().name() : null
            );
        }
        if (rc.value() == null) {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].value",
                "Valor de filtro obrigatório para o campo " + field.apiName() + ".",
                null
            );
        }

        return switch (field.valueType()) {
            case NUMERIC -> parseNumericCondition(field, rc.operator(), rc.value(), index, rateToUsd);
            case BOOLEAN -> parseBooleanCondition(field, rc.operator(), rc.value(), index);
            case ENUM -> parseEnumCondition(field, rc.operator(), rc.value(), index);
        };
    }

    private ResolvedCondition parseNumericCondition(
        RadarFilterField field,
        FilterOperator op,
        Object rawValue,
        int index,
        BigDecimal rateToUsd
    ) {
        BigDecimal parsed;
        try {
            if (rawValue instanceof BigDecimal bd) {
                parsed = bd;
            } else if (rawValue instanceof Number num) {
                parsed = new BigDecimal(num.toString());
            } else if (rawValue instanceof String str && !str.isBlank()) {
                parsed = new BigDecimal(str.trim());
            } else {
                throw new NumberFormatException("Unsupported type");
            }
        } catch (NumberFormatException ex) {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].value",
                "Valor decimal inválido para o campo numérico " + field.apiName() + ".",
                String.valueOf(rawValue)
            );
        }

        BigDecimal effectiveValue = field.monetaryUsd()
            ? parsed.multiply(rateToUsd, MC).setScale(8, RoundingMode.HALF_EVEN)
            : parsed;
        return new ResolvedCondition(field, op, effectiveValue, null, List.of());
    }

    private ResolvedCondition parseBooleanCondition(
        RadarFilterField field,
        FilterOperator op,
        Object rawValue,
        int index
    ) {
        Boolean parsed;
        if (rawValue instanceof Boolean b) {
            parsed = b;
        } else if (rawValue instanceof String s) {
            String norm = s.trim().toLowerCase(Locale.ROOT);
            if ("true".equals(norm)) {
                parsed = Boolean.TRUE;
            } else if ("false".equals(norm)) {
                parsed = Boolean.FALSE;
            } else {
                throw new RadarFilterValidationException(
                    "conditions[" + index + "].value",
                    "Valor booleano inválido para " + field.apiName() + ".",
                    s
                );
            }
        } else {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].value",
                "Valor booleano esperado para " + field.apiName() + ".",
                String.valueOf(rawValue)
            );
        }
        return new ResolvedCondition(field, op, null, parsed, List.of());
    }

    private ResolvedCondition parseEnumCondition(
        RadarFilterField field,
        FilterOperator op,
        Object rawValue,
        int index
    ) {
        List<String> values = new ArrayList<>();
        if (op == FilterOperator.IN) {
            if (!(rawValue instanceof Collection<?> col) || col.isEmpty() || col.size() > MAX_IN_VALUES) {
                throw new RadarFilterValidationException(
                    "conditions[" + index + "].value",
                    "Operador IN requer lista entre 1 e 20 valores válidos.",
                    String.valueOf(rawValue)
                );
            }
            for (Object item : col) {
                values.add(validateEnumToken(field, item, index));
            }
        } else {
            values.add(validateEnumToken(field, rawValue, index));
        }
        return new ResolvedCondition(field, op, null, null, values);
    }

    private String validateEnumToken(RadarFilterField field, Object item, int index) {
        if (!(item instanceof String str) || str.isBlank()) {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].value",
                "Valor categórico inválido para " + field.apiName() + ".",
                String.valueOf(item)
            );
        }
        String token = str.trim().toUpperCase(Locale.ROOT);
        if (!field.allowedEnumValues().isEmpty()) {
            if (!field.allowedEnumValues().contains(token)) {
                throw new RadarFilterValidationException(
                    "conditions[" + index + "].value",
                    "Valor '" + token + "' fora do domínio permitido para " + field.apiName() + ".",
                    token
                );
            }
        } else if (!TRANSITION_PATTERN.matcher(token).matches()) {
            throw new RadarFilterValidationException(
                "conditions[" + index + "].value",
                "Código de transição inválido para " + field.apiName() + ".",
                token
            );
        }
        return token;
    }

    private SortSpec validateSort(RadarViewKey viewKey, String rawSort) {
        String effectiveSort = (rawSort == null || rawSort.isBlank()) ? viewKey.defaultSort() : rawSort.trim();
        String[] parts = effectiveSort.split(",", -1);
        if (parts.length != 2) {
            throw new RadarFilterValidationException(
                "sort",
                "Formato de ordenação inválido; esperado '<campo>,<asc|desc>'.",
                effectiveSort
            );
        }
        String fieldName = parts[0].trim();
        String dirToken = parts[1].trim().toLowerCase(Locale.ROOT);

        RadarFilterField field = RadarFilterFieldRegistry.find(viewKey, fieldName)
            .filter(RadarFilterField::sortable)
            .orElseThrow(() -> new RadarFilterValidationException(
                "sort",
                "Campo de ordenação não permitido na whitelist da visão " + viewKey.slug() + ".",
                effectiveSort
            ));

        boolean ascending;
        if ("asc".equals(dirToken)) {
            ascending = true;
        } else if ("desc".equals(dirToken)) {
            ascending = false;
        } else {
            throw new RadarFilterValidationException(
                "sort",
                "Direção de ordenação inválida; use 'asc' ou 'desc'.",
                effectiveSort
            );
        }
        return new SortSpec(field, ascending);
    }
}
