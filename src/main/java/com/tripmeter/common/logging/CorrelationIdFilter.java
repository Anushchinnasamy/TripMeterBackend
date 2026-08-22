package com.tripmeter.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Tags every request with a correlation id, in MDC for every log line the
 * request touches and echoed back as {@code X-Request-Id} so a rider-facing
 * bug report ("it happened around 3pm") can be tied to a specific request
 * across client, server logs, and (once one exists) a frontend error report.
 * Reuses the caller's own {@code X-Request-Id} when present - useful for a
 * client-side retry that wants server logs for both attempts linked - rather
 * than always minting a fresh one.
 *
 * <p>Registered with {@link Ordered#HIGHEST_PRECEDENCE} so it runs before
 * Spring Security's own filter chain, not just before this app's filters -
 * an auth rejection logged by {@code JwtAuthenticationFilter} or the 401
 * written by {@code JsonAuthenticationEntryPoint} should still carry it.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String MDC_KEY = "correlationId";
    public static final String HEADER = "X-Request-Id";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String correlationId = isUsable(incoming) ? incoming : UUID.randomUUID().toString();
        MDC.put(MDC_KEY, correlationId);
        response.setHeader(HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }

    private boolean isUsable(String value) {
        return value != null && !value.isBlank() && value.length() <= 128;
    }
}
