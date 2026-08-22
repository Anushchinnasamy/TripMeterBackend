package com.tripmeter.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.vehicle.dto.ServiceDueResponse;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ServiceDueCalculatorTest {

    @Test
    void returnsNullWhenNotConfigured() {
        assertThat(ServiceDueCalculator.compute(BigDecimal.valueOf(1000), null, BigDecimal.valueOf(3000))).isNull();
        assertThat(ServiceDueCalculator.compute(BigDecimal.valueOf(1000), BigDecimal.valueOf(500), null)).isNull();
    }

    @Test
    void reportsOkWellWithinInterval() {
        ServiceDueResponse result = ServiceDueCalculator.compute(
                BigDecimal.valueOf(1500), BigDecimal.valueOf(1000), BigDecimal.valueOf(3000));

        assertThat(result.kmSinceService()).isEqualByComparingTo("500");
        assertThat(result.kmToService()).isEqualByComparingTo("2500");
        assertThat(result.status()).isEqualTo(ServiceDueStatus.OK);
    }

    @Test
    void reportsWarningUnder500KmRemaining() {
        ServiceDueResponse result = ServiceDueCalculator.compute(
                BigDecimal.valueOf(2700), BigDecimal.valueOf(0), BigDecimal.valueOf(3000));

        assertThat(result.kmToService()).isEqualByComparingTo("300");
        assertThat(result.status()).isEqualTo(ServiceDueStatus.WARNING);
    }

    @Test
    void reportsAlertWhenOverdue() {
        ServiceDueResponse result = ServiceDueCalculator.compute(
                BigDecimal.valueOf(3200), BigDecimal.valueOf(0), BigDecimal.valueOf(3000));

        assertThat(result.kmToService()).isEqualByComparingTo("-200");
        assertThat(result.status()).isEqualTo(ServiceDueStatus.ALERT);
    }

    @Test
    void exactly500Remaining_isNotYetWarning() {
        ServiceDueResponse result = ServiceDueCalculator.compute(
                BigDecimal.valueOf(2500), BigDecimal.valueOf(0), BigDecimal.valueOf(3000));

        assertThat(result.kmToService()).isEqualByComparingTo("500");
        assertThat(result.status()).isEqualTo(ServiceDueStatus.OK);
    }
}
