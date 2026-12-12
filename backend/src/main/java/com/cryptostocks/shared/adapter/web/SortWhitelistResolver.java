package com.cryptostocks.shared.adapter.web;

import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * Strict ORDER BY allowlist resolver preventing SQL/JPQL sort injection.
 */
@Component
public class SortWhitelistResolver {

    public Sort resolve(String rawSort, Map<String, String> allowedFieldMapping, Sort defaultSort) {
        Objects.requireNonNull(allowedFieldMapping, "allowedFieldMapping must not be null");
        Objects.requireNonNull(defaultSort, "defaultSort must not be null");

        if (rawSort == null || rawSort.isBlank()) {
            return defaultSort;
        }

        String trimmed = rawSort.trim();
        String[] parts = trimmed.split(",", -1);
        if (parts.length == 0 || parts.length > 2) {
            throw invalidSort(trimmed);
        }

        String requestedField = parts[0].trim();
        String mappedProperty = allowedFieldMapping.get(requestedField);
        if (mappedProperty == null) {
            throw invalidSort(trimmed);
        }

        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            String dirToken = parts[1].trim().toUpperCase(Locale.ROOT);
            if ("ASC".equals(dirToken)) {
                direction = Sort.Direction.ASC;
            } else if ("DESC".equals(dirToken)) {
                direction = Sort.Direction.DESC;
            } else {
                throw invalidSort(trimmed);
            }
        }

        return Sort.by(direction, mappedProperty);
    }

    private PlatformException invalidSort(String rawSort) {
        return new PlatformException(
            ErrorCode.VALIDATION_ERROR,
            400,
            "Critério de Ordenação Inválido",
            "O critério de ordenação informado não pertence à lista de campos permitidos: " + rawSort
        );
    }
}
