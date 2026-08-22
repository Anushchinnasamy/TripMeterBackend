package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.common.IndiaTime;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DocumentExpiryCalculatorTest {

    @Test
    void noExpiryDateIsAlwaysValid() {
        assertThat(DocumentExpiryCalculator.status(null)).isEqualTo(DocumentExpiryStatus.VALID);
        assertThat(DocumentExpiryCalculator.daysRemainingOrNull(null)).isNull();
    }

    @Test
    void farInTheFutureIsValid() {
        LocalDate expiry = IndiaTime.today().plusDays(90);
        assertThat(DocumentExpiryCalculator.status(expiry)).isEqualTo(DocumentExpiryStatus.VALID);
    }

    @Test
    void within30DaysIsExpiringSoon() {
        LocalDate expiry = IndiaTime.today().plusDays(10);
        assertThat(DocumentExpiryCalculator.status(expiry)).isEqualTo(DocumentExpiryStatus.EXPIRING_SOON);
        assertThat(DocumentExpiryCalculator.daysRemainingOrNull(expiry)).isEqualTo(10L);
    }

    @Test
    void pastDateIsExpired() {
        LocalDate expiry = IndiaTime.today().minusDays(5);
        assertThat(DocumentExpiryCalculator.status(expiry)).isEqualTo(DocumentExpiryStatus.EXPIRED);
        assertThat(DocumentExpiryCalculator.daysRemainingOrNull(expiry)).isEqualTo(-5L);
    }

    @Test
    void expiringTodayIsExpiringSoonNotExpired() {
        assertThat(DocumentExpiryCalculator.status(IndiaTime.today())).isEqualTo(DocumentExpiryStatus.EXPIRING_SOON);
    }
}
