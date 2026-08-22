package com.tripmeter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class RateLimiterTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Test
    void firstCallInAWindowSetsExpiryAndIsAllowed() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("key")).thenReturn(1L);

        RateLimiter rateLimiter = new RateLimiter(redisTemplate);
        boolean allowed = rateLimiter.tryAcquire("key", 5, Duration.ofMinutes(1));

        assertThat(allowed).isTrue();
        org.mockito.Mockito.verify(redisTemplate).expire("key", Duration.ofMinutes(1));
    }

    @Test
    void subsequentCallWithinLimitDoesNotResetExpiry() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("key")).thenReturn(3L);

        RateLimiter rateLimiter = new RateLimiter(redisTemplate);
        boolean allowed = rateLimiter.tryAcquire("key", 5, Duration.ofMinutes(1));

        assertThat(allowed).isTrue();
        org.mockito.Mockito.verify(redisTemplate, org.mockito.Mockito.never()).expire(anyString(), any(Duration.class));
    }

    @Test
    void callExceedingLimitIsRejected() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("key")).thenReturn(6L);

        RateLimiter rateLimiter = new RateLimiter(redisTemplate);
        boolean allowed = rateLimiter.tryAcquire("key", 5, Duration.ofMinutes(1));

        assertThat(allowed).isFalse();
    }

    @Test
    void redisFailureDegradesOpenRatherThanBlockingTheRider() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doThrow(new RedisConnectionFailureException("connection refused"))
                .when(valueOperations).increment("key");

        RateLimiter rateLimiter = new RateLimiter(redisTemplate);
        boolean allowed = rateLimiter.tryAcquire("key", 5, Duration.ofMinutes(1));

        assertThat(allowed).isTrue();
    }

    @Test
    void anyDataAccessExceptionDegradesOpen() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        doThrow(new QueryTimeoutException("timed out")).when(valueOperations).increment("key");

        RateLimiter rateLimiter = new RateLimiter(redisTemplate);
        boolean allowed = rateLimiter.tryAcquire("key", 5, Duration.ofMinutes(1));

        assertThat(allowed).isTrue();
    }
}
