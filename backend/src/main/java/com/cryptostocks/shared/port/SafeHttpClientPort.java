package com.cryptostocks.shared.port;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

public interface SafeHttpClientPort {

    /**
     * Valida host contra allowlist SSRF, resolve DNS bloqueando IPs privados/loopback/metadata,
     * desabilita redirects automáticos, aplica CircuitBreaker/TimeLimiter/Retry e impõe teto de payload.
     */
    HttpResponsePayload get(
        String sourceKey,
        URI targetUri,
        Map<String, String> headers,
        Duration readTimeout,
        int maxPayloadBytes
    );

    /**
     * Garante validação estrita de links externos https:// contra esquemas/hosts perigosos.
     */
    void assertAllowedExternalLink(String candidateUrl);

    record HttpResponsePayload(
        int statusCode,
        byte[] body,
        Map<String, String> responseHeaders,
        String etag,
        String lastModified
    ) {}
}
