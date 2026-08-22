package com.tripmeter.auth;

import java.time.Duration;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Tracks a short-lived "freshly re-entered their password" window per rider,
 * required by endpoints that reveal unmasked sensitive data. Backed by Redis
 * (no persistence on the free tier) by design: if the key vanishes the rider
 * simply has to re-verify - failing closed here is the safe default, unlike
 * the rate limiter in Phase 19 which must fail open.
 */
@Service
public class StepUpAuthService {

    private static final Duration STEP_UP_WINDOW = Duration.ofMinutes(5);

    private final StringRedisTemplate redisTemplate;

    public StepUpAuthService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void markVerified(UUID riderId) {
        redisTemplate.opsForValue().set(key(riderId), "1", STEP_UP_WINDOW);
    }

    public boolean isVerified(UUID riderId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key(riderId)));
    }

    private String key(UUID riderId) {
        return "stepup:" + riderId;
    }
}
