package com.cryptostocks.shared.adapter.security;

import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.port.OwnerContextPort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves and propagates OwnerId via Java 25 ScopedValue across virtual threads without ThreadLocal leaks.
 * Phase 1: binds deterministic DEFAULT_INSTANCE_OWNER (configured via app.owner.default-id).
 * Phase 2: automatically extracts UUID from authenticated Principal/JWT subject when present.
 */
@Component
public class OwnerContextFilter extends OncePerRequestFilter implements OwnerContextPort {

    private static final ScopedValue<OwnerId> CURRENT_OWNER = ScopedValue.newInstance();
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    private final OwnerId defaultOwnerId;

    public OwnerContextFilter(
        @Value("${app.owner.default-id:00000000-0000-0000-0000-000000000001}") String defaultOwnerUuid
    ) {
        this.defaultOwnerId = OwnerId.fromString(defaultOwnerUuid);
    }

    @Override
    public OwnerId currentOwner() {
        return CURRENT_OWNER.isBound() ? CURRENT_OWNER.get() : defaultOwnerId;
    }

    @Override
    public <T> T runAs(OwnerId ownerId, Supplier<T> action) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        Objects.requireNonNull(action, "action must not be null");
        return ScopedValue.where(CURRENT_OWNER, ownerId).call(action::get);
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        String requestId = resolveRequestId(request.getHeader("X-Request-Id"));
        String traceId = requestId.length() >= 16 ? requestId.substring(0, 16) : requestId;
        MDC.put("requestId", requestId);
        MDC.put("traceId", traceId);
        response.setHeader("X-Request-Id", requestId);

        OwnerId ownerId = resolveOwnerFromSecurityContext();
        try {
            ScopedValue.where(CURRENT_OWNER, ownerId).call(() -> {
                filterChain.doFilter(request, response);
                return null;
            });
        } catch (ServletException | IOException | RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ServletException("Error executing request within OwnerId ScopedValue", ex);
        } finally {
            MDC.remove("requestId");
            MDC.remove("traceId");
        }
    }

    private OwnerId resolveOwnerFromSecurityContext() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
            try {
                return new OwnerId(UUID.fromString(auth.getName()));
            } catch (IllegalArgumentException ignored) {
                // Phase 1 anonymous/non-UUID principal falls back to instance owner
            }
        }
        return defaultOwnerId;
    }

    private String resolveRequestId(String incoming) {
        if (incoming != null && SAFE_REQUEST_ID.matcher(incoming.trim()).matches()) {
            return incoming.trim();
        }
        return UUID.randomUUID().toString().replace("-", "");
    }
}
