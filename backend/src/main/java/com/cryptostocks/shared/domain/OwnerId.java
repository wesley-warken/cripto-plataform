package com.cryptostocks.shared.domain;

import java.util.Objects;
import java.util.UUID;

public record OwnerId(UUID value) {

    public static final OwnerId DEFAULT_INSTANCE_OWNER =
        new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000001"));

    public OwnerId {
        Objects.requireNonNull(value, "OwnerId value must not be null");
    }

    public static OwnerId fromString(String rawUuid) {
        Objects.requireNonNull(rawUuid, "OwnerId string must not be null");
        return new OwnerId(UUID.fromString(rawUuid.trim()));
    }
}
