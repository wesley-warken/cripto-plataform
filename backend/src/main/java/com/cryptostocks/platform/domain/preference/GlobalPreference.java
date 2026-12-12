package com.cryptostocks.platform.domain.preference;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Pure domain model for per-owner global platform preferences (pl_global_preference).
 * Defaults strictly to USD and PORTFOLIO on a clean instance (FR-001, FR-004).
 */
public record GlobalPreference(
    OwnerId ownerId,
    CurrencyCode preferredCurrency,
    String lastActiveModule,
    String displayTimezone,
    int version,
    Instant createdAt,
    Instant updatedAt
) {
    public static final CurrencyCode DEFAULT_CURRENCY = CurrencyCode.USD;
    public static final String DEFAULT_MODULE = "PORTFOLIO";
    public static final String DEFAULT_TIMEZONE = "America/Sao_Paulo";

    public static final Set<String> ALLOWED_MODULES = Set.of(
        "PORTFOLIO",
        "RADAR",
        "STOCKS",
        "BUBBLE",
        "TECHNICAL_ANALYSIS",
        "SOCIAL",
        "DEEP_CHART",
        "MONITOR_ALERTS",
        "NEWS",
        "MONEY_FLOW",
        "TOPO_HUNTER"
    );

    public GlobalPreference {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        Objects.requireNonNull(preferredCurrency, "preferredCurrency must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (version < 0) {
            throw new IllegalArgumentException("version must be >= 0");
        }
        lastActiveModule = validateModule(lastActiveModule);
        displayTimezone = validateTimezone(displayTimezone);
    }

    public static GlobalPreference defaultFor(OwnerId ownerId, Instant now) {
        return new GlobalPreference(
            ownerId,
            DEFAULT_CURRENCY,
            DEFAULT_MODULE,
            DEFAULT_TIMEZONE,
            0,
            now,
            now
        );
    }

    public GlobalPreference update(
        CurrencyCode newCurrency,
        String newLastActiveModule,
        String newDisplayTimezone,
        Instant now
    ) {
        Objects.requireNonNull(newCurrency, "preferredCurrency must not be null");
        Objects.requireNonNull(now, "now must not be null");
        String resolvedModule = (newLastActiveModule == null || newLastActiveModule.isBlank())
            ? this.lastActiveModule
            : newLastActiveModule;
        String resolvedTimezone = (newDisplayTimezone == null || newDisplayTimezone.isBlank())
            ? this.displayTimezone
            : newDisplayTimezone;
        return new GlobalPreference(
            this.ownerId,
            newCurrency,
            resolvedModule,
            resolvedTimezone,
            this.version,
            this.createdAt,
            now
        );
    }

    public ZoneId displayZoneId() {
        return ZoneId.of(displayTimezone);
    }

    private static String validateModule(String rawModule) {
        if (rawModule == null || rawModule.isBlank()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Módulo Inválido",
                "O módulo ativo informado não pode ser vazio."
            );
        }
        String normalized = rawModule.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_MODULES.contains(normalized)) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Módulo Não Reconhecido",
                "O módulo informado não é suportado pela plataforma: " + normalized
            );
        }
        return normalized;
    }

    private static String validateTimezone(String rawTimezone) {
        if (rawTimezone == null || rawTimezone.isBlank()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Fuso Horário Inválido",
                "O fuso horário IANA informado não pode ser vazio."
            );
        }
        String trimmed = rawTimezone.trim();
        if (trimmed.length() > 64 || !ZoneId.getAvailableZoneIds().contains(trimmed)) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Fuso Horário IANA Inválido",
                "O fuso horário informado não é um identificador IANA válido: " + trimmed
            );
        }
        return trimmed;
    }
}
