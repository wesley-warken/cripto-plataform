package com.cryptostocks.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OutboundUrlValidator;
import com.cryptostocks.shared.adapter.security.OwaspTextSanitizerAdapter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecretRedactingConverter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.adapter.web.SortWhitelistResolver;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.InetAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Comprehensive OWASP ASVS Level 2 security hardening tests for the shared foundation:
 * Security headers, strict CSP (img-src 'self' blob:), CORS allowlist, Actuator default-deny,
 * Bucket4j 429 RFC 9457, GlobalProblemDetailHandler (zero stack trace/SQL leaks),
 * SSRF & DNS-rebinding defense, OWASP HTML sanitizer, anti-Log Injection, SecretRedactingConverter,
 * SortWhitelistResolver, and Java 25 ScopedValue OwnerContextFilter.
 */
@WebMvcTest(controllers = SharedSecurityHardeningTest.ProbeController.class)
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class,
    SharedSecurityHardeningTest.ProbeController.class
})
@TestPropertySource(properties = {
    "app.security.cors.allowed-origins=http://localhost:5173",
    "app.security.rate-limit.enabled=true",
    "app.security.rate-limit.ai-per-minute=3",
    "app.security.rate-limit.ai-per-hour=15"
})
class SharedSecurityHardeningTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @Autowired
    private OwnerContextFilter ownerContextFilter;

    @BeforeEach
    void resetRateLimiters() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("Responses include all mandatory OWASP ASVS security headers and strict CSP without data: or unsafe-eval")
    void shouldEmitMandatorySecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/ping").secure(true))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Permissions-Policy", containsString("geolocation=()")))
            .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
            .andExpect(header().string("Strict-Transport-Security", containsString("includeSubDomains")))
            .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
            .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
            .andExpect(header().string("Content-Security-Policy", containsString("img-src 'self' blob:")))
            .andExpect(header().string("Content-Security-Policy", containsString("object-src 'none'")))
            .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
            .andExpect(header().string("Content-Security-Policy", not(containsString("data:"))))
            .andExpect(header().string("Content-Security-Policy", not(containsString("unsafe-eval"))))
            .andExpect(header().exists("X-Request-Id"));
    }

    @Test
    @DisplayName("CORS permits configured allowlist origin with required headers and blocks unauthorized origins")
    void shouldEnforceCorsAllowlist() throws Exception {
        mockMvc.perform(options("/api/v1/test-probe/ping")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type,Idempotency-Key,Authorization"))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Idempotency-Key")))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Retry-After")))
            .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("X-Request-Id")));

        mockMvc.perform(options("/api/v1/test-probe/ping")
                .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
            .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));

        assertThatThrownBy(() -> new SecurityConfig("*"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("NEVER contain '*'");
    }

    @Test
    @DisplayName("Sensitive Actuator endpoints and unmapped paths are denied by default-deny security policy")
    void shouldDenySensitiveActuatorAndUnknownRoutes() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/beans")).andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/heapdump")).andExpect(status().isForbidden());
        mockMvc.perform(get("/internal/secret")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Bucket4j enforces 3 req/min on AI endpoints and returns RFC 9457 429 with Retry-After")
    void shouldEnforceBucket4jAiRateLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/deep-chart/analyses")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/deep-chart/analyses")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.type").value("https://cryptostocks.local/errors/rate-limit-exceeded"))
            .andExpect(jsonPath("$.title").isNotEmpty())
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.detail").isNotEmpty())
            .andExpect(jsonPath("$.instance").value("/api/v1/deep-chart/analyses"))
            .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(jsonPath("$.traceId").isNotEmpty())
            .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
    }

    @Test
    @DisplayName("GlobalProblemDetailHandler returns RFC 9457 without leaking SQL or stack traces")
    void shouldHandleErrorsWithRfc9457WithoutInternalLeaks() throws Exception {
        mockMvc.perform(get("/api/v1/test-probe/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("UPSTREAM_UNAVAILABLE"))
            .andExpect(jsonPath("$.traceId").isNotEmpty())
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            .andExpect(content().string(not(containsString("SELECT * FROM"))))
            .andExpect(content().string(not(containsString("RuntimeException"))))
            .andExpect(content().string(not(containsString("at com.cryptostocks"))));

        mockMvc.perform(post("/api/v1/test-probe/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.violations[0].field").value("symbol"));
    }

    @Test
    @DisplayName("OutboundUrlValidator blocks SSRF, non-HTTPS, unlisted hosts, and DNS rebinding to private/metadata IPs")
    void shouldBlockSsrfAndDnsRebinding() throws Exception {
        InetAddress publicIp = InetAddress.getByName("1.1.1.1");
        OutboundUrlValidator publicValidator = new OutboundUrlValidator(
            List.of("api.binance.com", "public.api.bsky.app"),
            _ -> new InetAddress[]{publicIp}
        );

        // Allowed host resolving to public IP passes
        publicValidator.validateOutboundUri(URI.create("https://api.binance.com/api/v3/ticker/price"));

        // Non-HTTPS, unlisted host, credentials, non-443 port all blocked
        assertThatThrownBy(() -> publicValidator.validateOutboundUri(URI.create("http://api.binance.com/api")))
            .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> publicValidator.validateOutboundUri(URI.create("https://evil.example.com/data")))
            .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> publicValidator.validateOutboundUri(URI.create("https://user:pass@api.binance.com/api")))
            .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> publicValidator.validateOutboundUri(URI.create("https://api.binance.com:8443/api")))
            .isInstanceOf(PlatformException.class);

        // DNS rebinding to loopback, RFC1918, cloud metadata, IPv6 loopback, and ULA all blocked
        List<String> privateTargets = List.of(
            "127.0.0.1",
            "10.0.0.5",
            "172.16.10.2",
            "192.168.1.10",
            "169.254.169.254",
            "::1",
            "fc00::1"
        );
        for (String ip : privateTargets) {
            InetAddress forbidden = InetAddress.getByName(ip);
            OutboundUrlValidator rebindingValidator = new OutboundUrlValidator(
                List.of("api.binance.com"),
                _ -> new InetAddress[]{forbidden}
            );
            assertThatThrownBy(() -> rebindingValidator.validateOutboundUri(URI.create("https://api.binance.com/api")))
                .as("DNS rebinding to %s must be blocked", ip)
                .isInstanceOf(PlatformException.class);
        }
    }

    @Test
    @DisplayName("OWASP TextSanitizer strips XSS/Log Injection, blocks unsafe URLs, enforces non-advisory tone, and redacts secrets")
    void shouldSanitizeXssLogInjectionAndRedactSecrets() {
        OutboundUrlValidator validator = new OutboundUrlValidator(List.of("api.binance.com"), _ -> new InetAddress[0]);
        OwaspTextSanitizerAdapter sanitizer = new OwaspTextSanitizerAdapter(validator);

        String xssClean = sanitizer.toStrictPlainText(
            "<script>alert('xss')</script><img src=x onerror=alert(1)>Bitcoin <b>ETF</b>",
            200
        );
        assertThat(xssClean).doesNotContain("<script>", "alert(", "onerror", "<img", "<b>");
        assertThat(xssClean).contains("Bitcoin", "ETF");

        String logClean = sanitizer.sanitizeForLog("user=BTC\r\n[FAKE] level=ERROR\u001B[31mred");
        assertThat(logClean).doesNotContain("\r", "\n", "\u001B");

        assertThat(sanitizer.sanitizeExternalHttpsUrl("https://www.coindesk.com/markets/btc"))
            .isEqualTo("https://www.coindesk.com/markets/btc");
        assertThatThrownBy(() -> sanitizer.sanitizeExternalHttpsUrl("javascript:alert(1)"))
            .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> sanitizer.sanitizeExternalHttpsUrl("data:text/html,<script>alert(1)</script>"))
            .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> sanitizer.sanitizeExternalHttpsUrl("http://insecure.example.com/news"))
            .isInstanceOf(PlatformException.class);

        String nonAdvisory = sanitizer.enforceNonAdvisoryTone("Compre agora com alvo garantido em BTC.");
        assertThat(nonAdvisory.toLowerCase()).doesNotContain("compre agora", "alvo garantido");

        String redacted = SecretRedactingConverter.redactAndEscape(
            "Calling provider Authorization: Bearer eyJhbGciOiJIUzI1NiJ9 api_key=AIzaSySecretKey123456789012345\nnextline"
        );
        assertThat(redacted).doesNotContain("eyJhbGciOiJIUzI1NiJ9", "AIzaSySecretKey123456789012345", "\n");
        assertThat(redacted).contains("[REDACTED]");
    }

    @Test
    @DisplayName("SortWhitelistResolver accepts allowlisted sort keys and rejects arbitrary/SQL-injection inputs")
    void shouldEnforceSortAllowlist() {
        SortWhitelistResolver resolver = new SortWhitelistResolver();
        Map<String, String> allowlist = Map.of(
            "rank", "rankPosition",
            "engagementScore", "engagementScore"
        );

        Sort resolved = resolver.resolve("engagementScore,desc", allowlist, Sort.by("rankPosition"));
        assertThat(resolved.getOrderFor("engagementScore")).isNotNull();
        assertThat(resolved.getOrderFor("engagementScore").getDirection()).isEqualTo(Sort.Direction.DESC);

        assertThatThrownBy(() -> resolver.resolve("rank; DROP TABLE sh_assets--", allowlist, Sort.by("rankPosition")))
            .isInstanceOf(PlatformException.class);
    }

    @Test
    @DisplayName("OwnerContextFilter propagates OwnerId safely via Java 25 ScopedValue")
    void shouldScopeOwnerIdViaScopedValue() {
        assertThat(ownerContextFilter.currentOwner()).isEqualTo(OwnerId.DEFAULT_INSTANCE_OWNER);

        OwnerId customOwner = new OwnerId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
        OwnerId observed = ownerContextFilter.runAs(customOwner, ownerContextFilter::currentOwner);

        assertThat(observed).isEqualTo(customOwner);
        assertThat(ownerContextFilter.currentOwner()).isEqualTo(OwnerId.DEFAULT_INSTANCE_OWNER);
    }

    @RestController
    @RequestMapping("/api/v1")
    static class ProbeController {

        @GetMapping("/test-probe/ping")
        Map<String, String> ping() {
            return Map.of("status", "ok");
        }

        @GetMapping("/test-probe/boom")
        Map<String, String> boom() {
            throw new RuntimeException("SELECT * FROM sh_assets WHERE internal_secret='leak'");
        }

        @PostMapping("/test-probe/validate")
        Map<String, String> validate(@Valid @RequestBody ProbeInput input) {
            return Map.of("symbol", input.symbol());
        }

        @PostMapping("/deep-chart/analyses")
        Map<String, String> mockAiEndpoint() {
            return Map.of("accepted", "true");
        }

        record ProbeInput(@NotBlank String symbol) {}
    }
}
