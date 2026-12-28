package com.tripmeter.rider;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.sms.SmsSender;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private RiderProfileRepository riderProfileRepository;

    @Mock
    private Environment environment;

    @Mock
    private SmsSender smsSender;

    private OtpService service;
    private final UUID riderId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new OtpService(redisTemplate, riderProfileRepository, environment, smsSender);
        RiderProfile profile = new RiderProfile();
        profile.setRecoveryPhone("+919999999999");
        when(riderProfileRepository.findById(riderId)).thenReturn(Optional.of(profile));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);
    }

    @Test
    void prodSendSuccessStoresHashAndKeepsRateLimitSlot() {
        when(environment.matchesProfiles("prod")).thenReturn(true);
        when(smsSender.send(eq("+919999999999"), contains("verification code"))).thenReturn(SmsSender.SendResult.SENT);

        service.requestOtp(riderId);

        verify(valueOperations).set(eq("otp:" + riderId), anyString(), eq(Duration.ofMinutes(10)));
        verify(valueOperations, never()).decrement(anyString());
    }

    @Test
    void prodNotConfiguredRefundsRateLimitAndStoresNothing() {
        when(environment.matchesProfiles("prod")).thenReturn(true);
        when(smsSender.send(anyString(), anyString())).thenReturn(SmsSender.SendResult.NOT_CONFIGURED);

        assertThatThrownBy(() -> service.requestOtp(riderId))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOT_CONFIGURED);

        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
        verify(valueOperations).decrement("otp-rate:" + riderId);
    }

    @Test
    void prodSendFailureRefundsRateLimitAndStoresNothing() {
        when(environment.matchesProfiles("prod")).thenReturn(true);
        when(smsSender.send(anyString(), anyString())).thenReturn(SmsSender.SendResult.FAILED);

        assertThatThrownBy(() -> service.requestOtp(riderId))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.OTP_SEND_FAILED);

        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
        verify(valueOperations).decrement("otp-rate:" + riderId);
    }

    @Test
    void devLogsInsteadOfSendingAndStillStoresHash() {
        when(environment.matchesProfiles("prod")).thenReturn(false);

        service.requestOtp(riderId);

        verify(smsSender, never()).send(anyString(), anyString());
        verify(valueOperations).set(eq("otp:" + riderId), anyString(), eq(Duration.ofMinutes(10)));
    }

    @Test
    void rateLimitExceededIsRejectedBeforeAnySend() {
        when(valueOperations.increment(anyString())).thenReturn(4L);

        assertThatThrownBy(() -> service.requestOtp(riderId))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.RATE_LIMITED);

        verify(smsSender, never()).send(anyString(), anyString());
    }
}
