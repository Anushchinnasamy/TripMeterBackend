package com.tripmeter.ratelimit;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Fixed-window counter backed by Redis {@code INCR}/{@code EXPIRE} - not
 * perfectly smooth at window boundaries, but simple, and Redis on the free
 * tier has no persistence anyway so nothing here needs to survive a restart.
 *
 * <p><b>Degrades open.</b> A rate limiter's job is to protect the app from
 * abuse, not to become a second way for the app to go down - if Redis itself
 * is unreachable, every request is allowed through rather than every rider
 * being locked out by a vanished cache. This is the opposite failure mode
 * from {@code StepUpAuthService}, which fails closed on purpose because a
 * missing step-up key must never be treated as "already verified."
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimiter {

    private final StringRedisTemplate redisTemplate;

    /** True if this call is within {@code limit} for the current window; false if it should be rejected. */
    public boolean tryAcquire(String key, int limit, Duration window) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count == null) {
                return true;
            }
            if (count == 1L) {
                redisTemplate.expire(key, window);
            }
            return count <= limit;
        } catch (DataAccessException e) {
            log.warn("Rate limiter Redis call failed for key {}, degrading open: {}", key, e.getMessage());
            return true;
        }
    }
}
