package com.tripmeter.rider;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.sms.SmsSender;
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
 * correctness problem).
 *
 * <p>Delivery: in {@code prod} the code goes through {@link SmsSender}; with
 * no SMS provider configured that refuses honestly with
 * {@code NOT_CONFIGURED} rather than pretending to send a code nobody
 * receives. Outside prod the code is only logged (dev convenience, never
 * happens in prod). The hash is stored - and the hourly rate-limit slot is
 * kept - only once delivery succeeds, so a failed send neither invalidates
 * a previously delivered code nor burns one of the rider's 3 hourly
 * requests.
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
    private final SmsSender smsSender;

    public OtpService(
            StringRedisTemplate redisTemplate,
            RiderProfileRepository riderProfileRepository,
            Environment environment,
            SmsSender smsSender) {
        this.redisTemplate = redisTemplate;
        this.riderProfileRepository = riderProfileRepository;
        this.environment = environment;
        this.smsSender = smsSender;
    }

    public void requestOtp(UUID riderId) {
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
            refundRateLimitSlot(riderId);
            throw new BusinessException(ErrorCode.RATE_LIMITED, "Too many OTP requests - try again later");
        }

        String otp = generateSixDigitCode();
        try {
            deliver(riderId, profile.getRecoveryPhone(), otp);
        } catch (BusinessException e) {
            refundRateLimitSlot(riderId);
            throw e;
        }

        redisTemplate.opsForValue().set(otpKey(riderId), OTP_ENCODER.encode(otp), OTP_TTL);
    }

    /**
     * Throws when the code was not delivered, so the rider gets an honest
     * error instead of waiting for a text that never arrives; the caller
     * refunds the rate-limit slot and leaves any previous code untouched.
     */
    private void deliver(UUID riderId, String recoveryPhone, String otp) {
        if (!environment.matchesProfiles("prod")) {
            // dev-only: no real SMS is sent outside prod.
            log.info("OTP for rider {}: {} (dev-only log, never happens in prod)", riderId, otp);
            return;
        }

        SmsSender.SendResult result = smsSender.send(
                recoveryPhone, "Your TripMeter verification code is " + otp + ". It expires in 10 minutes.");
        switch (result) {
            case SENT -> {
                // delivered - caller stores the hash
            }
            case NOT_CONFIGURED -> throw new BusinessException(
                    ErrorCode.NOT_CONFIGURED, "SMS provider is not configured");
            case FAILED -> throw new BusinessException(
                    ErrorCode.OTP_SEND_FAILED, "Couldn't send the OTP - please try again later");
        }
    }

    private void refundRateLimitSlot(UUID riderId) {
        redisTemplate.opsForValue().decrement(rateLimitKey(riderId));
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
