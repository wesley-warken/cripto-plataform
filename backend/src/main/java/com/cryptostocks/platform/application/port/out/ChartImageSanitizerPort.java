package com.cryptostocks.platform.application.port.out;

public interface ChartImageSanitizerPort {

    SanitizedChartImage sanitize(byte[] rawBytes, String originalFilename, String declaredContentType);

    record SanitizedChartImage(
        byte[] sanitizedBytes,
        String detectedOriginalMime,
        String sanitizedMimeType,
        long sanitizedSizeBytes,
        int imageWidth,
        int imageHeight
    ) {}
}
