package com.cryptostocks.shared.adapter.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Spring Security 7 hardened configuration (OWASP ASVS Level 2).
 * Stateless, default-deny, strict CSP (img-src 'self' blob:), explicit CORS allowlist,
 * HSTS, nosniff, DENY framing, no-referrer, Permissions-Policy, and Actuator restricted to health.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String CONTENT_SECURITY_POLICY =
        "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' blob:; font-src 'self'; connect-src 'self'; "
            + "object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'";

    public static final String PERMISSIONS_POLICY =
        "geolocation=(), microphone=(), camera=(), payment=(), usb=()";

    private final List<String> allowedOrigins;

    public SecurityConfig(
        @Value("${app.security.cors.allowed-origins:http://localhost:5173}") String rawAllowedOrigins
    ) {
        List<String> parsed = Arrays.stream(rawAllowedOrigins.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
        if (parsed.isEmpty() || parsed.contains("*")) {
            throw new IllegalStateException(
                "CORS allowed-origins must be a non-empty explicit allowlist and NEVER contain '*'");
        }
        this.allowedOrigins = parsed;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        OwnerContextFilter ownerContextFilter,
        Bucket4jRateLimitFilter rateLimitFilter
    ) throws Exception {
        http
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                .frameOptions(frame -> frame.deny())
                .contentTypeOptions(cto -> {})
                .referrerPolicy(rp -> rp.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31_536_000L))
                .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", PERMISSIONS_POLICY))
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/**").permitAll()
                .requestMatchers(
                    "/actuator/health",
                    "/actuator/health/liveness",
                    "/actuator/health/readiness"
                ).permitAll()
                .anyRequest().denyAll()
            )
            .addFilterBefore(ownerContextFilter, AuthorizationFilter.class)
            .addFilterAfter(rateLimitFilter, OwnerContextFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
            "Content-Type",
            "Accept",
            "X-Request-Id",
            "Idempotency-Key",
            "Authorization"
        ));
        config.setExposedHeaders(List.of("Retry-After", "X-Request-Id"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public FilterRegistrationBean<OwnerContextFilter> ownerContextFilterRegistration(OwnerContextFilter filter) {
        FilterRegistrationBean<OwnerContextFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<Bucket4jRateLimitFilter> rateLimitFilterRegistration(Bucket4jRateLimitFilter filter) {
        FilterRegistrationBean<Bucket4jRateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
