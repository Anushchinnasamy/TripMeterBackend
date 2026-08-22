package com.tripmeter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.FilterChain;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Verifies routing - which limit applies to which path/method - independent
 * of {@link RateLimiterTest}, which already covers the underlying Redis
 * counting/degrade-open logic in isolation.
 */
@ExtendWith(MockitoExtension.class)
class RateLimitFilterTest {

    @Mock
    private RateLimiter rateLimiter;

    @Mock
    private FilterChain filterChain;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private RateLimitFilter newFilter() {
        RateLimitFilter filter = new RateLimitFilter(rateLimiter, objectMapper);
        ReflectionTestUtils.setField(filter, "globalLimitPerRider", 100);
        ReflectionTestUtils.setField(filter, "authLimitPerIp", 10);
        ReflectionTestUtils.setField(filter, "otpLimit", 3);
        ReflectionTestUtils.setField(filter, "documentUploadLimit", 20);
        return filter;
    }

    private void authenticateAs(UUID riderId) {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(riderId, null, List.of()));
    }

    @Test
    void authPathIsCheckedAgainstTheAuthBucketByIp() throws Exception {
        when(rateLimiter.tryAcquire(eq("ratelimit:auth:127.0.0.1"), eq(10), eq(Duration.ofMinutes(1))))
                .thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void authPathExceedingLimitReturns429AndNeverReachesTheChain() throws Exception {
        when(rateLimiter.tryAcquire(eq("ratelimit:auth:127.0.0.1"), eq(10), eq(Duration.ofMinutes(1))))
                .thenReturn(false);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verify(filterChain, never()).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isEqualTo("60");
        assertThat(response.getContentAsString()).contains("RATE_LIMITED");
    }

    @Test
    void otpPathIsCheckedAgainstTheOtpBucketByRiderWhenAuthenticated() throws Exception {
        UUID riderId = UUID.randomUUID();
        authenticateAs(riderId);
        when(rateLimiter.tryAcquire(eq("ratelimit:otp:" + riderId), eq(3), eq(Duration.ofHours(1))))
                .thenReturn(true);
        when(rateLimiter.tryAcquire(eq("ratelimit:global:" + riderId), eq(100), eq(Duration.ofMinutes(1))))
                .thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/me/phone/request-otp");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void documentUploadPathIsCheckedAgainstItsOwnBucketOnTopOfTheGlobalOne() throws Exception {
        UUID riderId = UUID.randomUUID();
        authenticateAs(riderId);
        when(rateLimiter.tryAcquire(eq("ratelimit:docupload:" + riderId), eq(20), eq(Duration.ofHours(1))))
                .thenReturn(true);
        when(rateLimiter.tryAcquire(eq("ratelimit:global:" + riderId), eq(100), eq(Duration.ofMinutes(1))))
                .thenReturn(true);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/documents");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verify(rateLimiter).tryAcquire(eq("ratelimit:docupload:" + riderId), eq(20), eq(Duration.ofHours(1)));
        verify(rateLimiter).tryAcquire(eq("ratelimit:global:" + riderId), eq(100), eq(Duration.ofMinutes(1)));
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void unauthenticatedRequestToAnOrdinaryPathHasNoGlobalBucketToCheck() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/vehicles");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verifyNoInteractions(rateLimiter);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void healthEndpointIsExemptFromRateLimiting() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse response = new MockHttpServletResponse();

        newFilter().doFilter(request, response, filterChain);

        verifyNoInteractions(rateLimiter);
        verify(filterChain).doFilter(request, response);
    }
}
