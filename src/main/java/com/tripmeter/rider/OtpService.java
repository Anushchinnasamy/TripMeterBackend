package com.tripmeter.rider;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recovery-phone OTP. Only the BCrypt hash is stored (in Redis, with the
 * matching 10-minute expiry - a vanished cache here just means the rider
 * requests a fresh code, which is an acceptable degradation, not a
 * correctness problem). In {@code prod} with no SMS provider wired up, this
 * refuses honestly with {@code NOT_CONFIGURED} rather than pretending to send
 * a code nobody receives.
 */
@Slf4j
@Service
public class OtpService {

    private static final Duration OTP_TTL = Duration.ofMinutes(10);
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofHours(1);
    private static final int RATE_LIMIT_MAX_REQUESTS = 3;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final BCryptPasswordEncoder OTP_ENCODER = new BCryptPasswordEncoder();

    private final StringRedisTemplate redisTemplate;
    private final RiderProfileRepository riderProfileRepository;
    private final Environment environment;

    public OtpService(
            StringRedisTemplate redisTemplate, RiderProfileRepository riderProfileRepository, Environment environment) {
        this.redisTemplate = redisTemplate;
        this.riderProfileRepository = riderProfileRepository;
        this.environment = environment;
    }

    public void requestOtp(UUID riderId) {
        if (environment.matchesProfiles("prod")) {
            throw new BusinessException(ErrorCode.NOT_CONFIGURED, "SMS provider is not configured");
        }

        RiderProfile profile = riderProfileRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider profile not found"));
        if (profile.getRecoveryPhone() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "No recovery phone on file - set one via PUT /api/v1/me first");
        }

        Long attempts = redisTemplate.opsForValue().increment(rateLimitKey(riderId));
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(rateLimitKey(riderId), RATE_LIMIT_WINDOW);
        }
        if (attempts != null && attempts > RATE_LIMIT_MAX_REQUESTS) {
            throw new BusinessException(ErrorCode.RATE_LIMITED, "Too many OTP requests - try again later");
        }

        String otp = generateSixDigitCode();
        redisTemplate.opsForValue().set(otpKey(riderId), OTP_ENCODER.encode(otp), OTP_TTL);

        // dev-only: there is no real SMS provider wired up yet.
        log.info("OTP for rider {}: {} (dev-only log, never happens in prod)", riderId, otp);
    }

    @Transactional
    public void verifyOtp(UUID riderId, String submittedOtp) {
        String storedHash = redisTemplate.opsForValue().get(otpKey(riderId));
        if (storedHash == null) {
            throw new BusinessException(ErrorCode.OTP_EXPIRED, "No OTP pending - request a new one");
        }
        if (!OTP_ENCODER.matches(submittedOtp, storedHash)) {
            throw new BusinessException(ErrorCode.OTP_INVALID, "Incorrect code");
        }

        redisTemplate.delete(otpKey(riderId));

        RiderProfile profile = riderProfileRepository.findById(riderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Rider profile not found"));
        profile.setRecoveryPhoneVerifiedAt(Instant.now());
        riderProfileRepository.save(profile);
    }

    private static String generateSixDigitCode() {
        int code = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    private static String otpKey(UUID riderId) {
        return "otp:" + riderId;
    }

    private static String rateLimitKey(UUID riderId) {
        return "otp-rate:" + riderId;
    }
}
