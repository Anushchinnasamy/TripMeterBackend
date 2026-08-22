package com.tripmeter.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tripmeter.common.ApiError;
import com.tripmeter.common.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs after {@code JwtAuthenticationFilter} (registered {@code addFilterAfter}
 * in {@code SecurityConfig}) so the rider id is already on the security
 * context when present. Checks every limit that applies to this request -
 * a global per-rider cap plus, for a handful of specifically named routes, a
 * tighter one - and rejects with {@code 429 RATE_LIMITED} on the first one
 * that's exceeded. Infra endpoints (health, docs, the job runner's own
 * token-gated trigger) are exempt - they're not rider-driven traffic.
 *
 * <p>Every limit is a property, not a constant - {@code application-test.yml}
 * raises them all well above what the existing integration suite could ever
 * hit in a minute (that suite calls {@code /api/v1/auth/register} a dozen
 * times in one class alone), while {@code RateLimitIntegrationTest} lowers
 * just the one it's testing via a property override, so the mechanism itself
 * is still verified end-to-end without every other test class tripping it.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration GLOBAL_WINDOW = Duration.ofMinutes(1);
    private static final Duration AUTH_WINDOW = Duration.ofMinutes(1);
    private static final Duration OTP_WINDOW = Duration.ofHours(1);
    private static final Duration DOCUMENT_UPLOAD_WINDOW = Duration.ofHours(1);

    private static final String OTP_REQUEST_PATH = "/api/v1/me/phone/request-otp";
    private static final String DOCUMENT_UPLOAD_PATH = "/api/v1/documents";

    private final RateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    @Value("${tripmeter.rate-limit.global-per-rider-per-minute:100}")
    private int globalLimitPerRider;

    @Value("${tripmeter.rate-limit.auth-per-ip-per-minute:10}")
    private int authLimitPerIp;

    @Value("${tripmeter.rate-limit.otp-per-hour:3}")
    private int otpLimit;

    @Value("${tripmeter.rate-limit.document-upload-per-hour:20}")
    private int documentUploadLimit;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/api/v1/jobs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String ip = clientIp(request);
        UUID riderId = currentRiderId();

        if (path.startsWith("/api/v1/auth/")
                && !acquire("ratelimit:auth:" + ip, authLimitPerIp, AUTH_WINDOW, path, response)) {
            return;
        }
        if (path.equals(OTP_REQUEST_PATH) && HttpMethod.POST.matches(request.getMethod())
                && !acquire("ratelimit:otp:" + (riderId != null ? riderId : ip), otpLimit, OTP_WINDOW, path, response)) {
            return;
        }
        if (path.equals(DOCUMENT_UPLOAD_PATH) && HttpMethod.POST.matches(request.getMethod()) && riderId != null
                && !acquire("ratelimit:docupload:" + riderId, documentUploadLimit, DOCUMENT_UPLOAD_WINDOW, path, response)) {
            return;
        }
        if (riderId != null
                && !acquire("ratelimit:global:" + riderId, globalLimitPerRider, GLOBAL_WINDOW, path, response)) {
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean acquire(String key, int limit, Duration window, String path, HttpServletResponse response)
            throws IOException {
        if (rateLimiter.tryAcquire(key, limit, window)) {
            return true;
        }
        reject(response, window, path);
        return false;
    }

    private void reject(HttpServletResponse response, Duration window, String path) throws IOException {
        response.setStatus(ErrorCode.RATE_LIMITED.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Retry-After", String.valueOf(window.toSeconds()));
        ApiError body = ApiError.of(ErrorCode.RATE_LIMITED, "Too many requests, try again later", path);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }

    private UUID currentRiderId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UUID riderId) {
            return riderId;
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
