package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.shared.domain.OwnerId;
import java.util.Optional;
import java.util.UUID;

public interface ChartImageStoragePort {

    void store(OwnerId ownerId, UUID sanitizedImageKey, String sanitizedMimeType, byte[] sanitizedBytes);

    Optional<byte[]> load(OwnerId ownerId, UUID sanitizedImageKey, String sanitizedMimeType);

    void delete(OwnerId ownerId, UUID sanitizedImageKey, String sanitizedMimeType);
}
