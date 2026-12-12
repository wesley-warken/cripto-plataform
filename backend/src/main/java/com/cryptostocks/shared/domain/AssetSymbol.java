package com.cryptostocks.shared.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record AssetSymbol(String value) {

    private static final Pattern VALID_PATTERN = Pattern.compile("^[A-Z0-9._-]{1,24}$");

    public AssetSymbol {
        Objects.requireNonNull(value, "AssetSymbol must not be null");
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!VALID_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                "Invalid AssetSymbol format; expected 1..24 chars of [A-Z0-9._-]");
        }
        value = normalized;
    }

    public static AssetSymbol of(String raw) {
        return new AssetSymbol(raw);
    }
}
