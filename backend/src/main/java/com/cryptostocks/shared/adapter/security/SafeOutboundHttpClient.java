package com.cryptostocks.shared.adapter.security;

import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Hardened outbound HTTP client implementing SafeHttpClientPort over Spring RestClient
 * with HttpClient.Redirect.NEVER, pre-flight SSRF/DNS-rebinding validation, bounded payload
 * streaming, and Resilience4j CircuitBreaker + capped exponential-backoff Retry.
 */
@Component
public class SafeOutboundHttpClient implements SafeHttpClientPort {

    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(10);
    private static final int DEFAULT_MAX_PAYLOAD_BYTES = 2 * 1024 * 1024;

    private final OutboundUrlValidator urlValidator;
    private final HttpClient jdkHttpClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;

    public SafeOutboundHttpClient(OutboundUrlValidator urlValidator) {
        this.urlValidator = Objects.requireNonNull(urlValidator, "urlValidator must not be null");
        this.jdkHttpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(DEFAULT_CONNECT_TIMEOUT)
            .build();

        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
            .slidingWindowSize(10)
            .failureRateThreshold(50.0f)
            .waitDurationInOpenState(Duration.ofSeconds(60))
            .permittedNumberOfCallsInHalfOpenState(2)
            .ignoreExceptions(PlatformException.class)
            .build();
        this.circuitBreakerRegistry = CircuitBreakerRegistry.of(cbConfig);

        RetryConfig retryConfig = RetryConfig.custom()
            .maxAttempts(2) // initial call + at most 1 transient retry (never retries HTTP 429)
            .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(Duration.ofMillis(400), 2.0, 0.25))
            .retryOnException(ex -> ex instanceof TransientUpstreamException)
            .build();
        this.retryRegistry = RetryRegistry.of(retryConfig);
    }

    @Override
    public HttpResponsePayload get(
        String sourceKey,
        URI targetUri,
        Map<String, String> headers,
        Duration readTimeout,
        int maxPayloadBytes
    ) {
        String key = (sourceKey == null || sourceKey.isBlank()) ? "default" : sourceKey;
        Duration effectiveTimeout = readTimeout != null && !readTimeout.isNegative() && !readTimeout.isZero()
            ? readTimeout
            : DEFAULT_READ_TIMEOUT;
        int effectiveMaxBytes = maxPayloadBytes > 0 ? maxPayloadBytes : DEFAULT_MAX_PAYLOAD_BYTES;

        // Pre-flight SSRF & DNS-rebinding check BEFORE circuit/retry execution
        urlValidator.validateOutboundUri(targetUri);

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(key);
        Retry retry = retryRegistry.retry(key);

        try {
            return CircuitBreaker.decorateSupplier(
                cb,
                Retry.decorateSupplier(retry, () -> executeSingleGet(targetUri, headers, effectiveTimeout, effectiveMaxBytes))
            ).get();
        } catch (PlatformException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new PlatformException(
                ErrorCode.UPSTREAM_UNAVAILABLE,
                503,
                "Fonte Externa Temporariamente Indisponível",
                "Não foi possível consultar a fonte externa " + key + " no momento."
            );
        }
    }

    @Override
    public void assertAllowedExternalLink(String candidateUrl) {
        urlValidator.validateExternalLink(candidateUrl);
    }

    private HttpResponsePayload executeSingleGet(
        URI targetUri,
        Map<String, String> headers,
        Duration readTimeout,
        int maxPayloadBytes
    ) {
        urlValidator.validateOutboundUri(targetUri);

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(jdkHttpClient);
        requestFactory.setReadTimeout(readTimeout);

        RestClient client = RestClient.builder()
            .requestFactory(requestFactory)
            .build();

        return client.get()
            .uri(targetUri)
            .headers(httpHeaders -> {
                httpHeaders.set(HttpHeaders.USER_AGENT, "BitKrynPlatform/1.0 (+https://bitkryn.local)");
                if (headers != null) {
                    headers.forEach((k, v) -> {
                        if (k != null && v != null && !k.equalsIgnoreCase(HttpHeaders.HOST)) {
                            httpHeaders.set(k, v);
                        }
                    });
                }
            })
            .exchange((_, response) -> {
                int status = response.getStatusCode().value();
                if (status >= 300 && status < 400) {
                    throw new PlatformException(
                        ErrorCode.UPSTREAM_UNAVAILABLE,
                        502,
                        "Redirecionamento Externo Bloqueado",
                        "Redirecionamentos HTTP automáticos são bloqueados por política de segurança."
                    );
                }
                if (status >= 500) {
                    throw new TransientUpstreamException("Upstream HTTP " + status);
                }
                byte[] body = readBounded(response.getBody(), maxPayloadBytes);
                Map<String, String> flatHeaders = flattenHeaders(response.getHeaders());
                String etag = response.getHeaders().getFirst(HttpHeaders.ETAG);
                String lastModified = response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED);
                return new HttpResponsePayload(status, body, flatHeaders, etag, lastModified);
            });
    }

    private byte[] readBounded(InputStream inputStream, int maxBytes) throws IOException {
        if (inputStream == null) {
            return new byte[0];
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new PlatformException(
                    ErrorCode.PAYLOAD_TOO_LARGE,
                    502,
                    "Resposta Externa Acima do Limite",
                    "O payload retornado pela fonte externa excedeu o teto de segurança configurado."
                );
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private Map<String, String> flattenHeaders(HttpHeaders headers) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : headers.headerSet()) {
            if (!entry.getValue().isEmpty()) {
                map.put(entry.getKey(), String.join(", ", entry.getValue()));
            }
        }
        return Map.copyOf(map);
    }

    private static final class TransientUpstreamException extends RuntimeException {
        TransientUpstreamException(String message) {
            super(message);
        }
    }
}
