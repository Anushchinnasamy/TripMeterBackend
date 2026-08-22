package com.tripmeter.ev;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class EvBreakevenCalculatorTest {

    @Test
    void missingCurrentCostPerKmIsInsufficientData() {
        EvBreakevenCalculator.Result result =
                EvBreakevenCalculator.compute(null, new BigDecimal("1.00"), new BigDecimal("150000"), new BigDecimal("1000"));
        assertThat(result.reason()).isEqualTo(EvBreakevenCalculator.Reason.INSUFFICIENT_DATA);
        assertThat(result.breakevenKm()).isNull();
    }

    @Test
    void zeroOrMissingMonthlyDistanceIsInsufficientData() {
        EvBreakevenCalculator.Result result = EvBreakevenCalculator.compute(
                new BigDecimal("3.00"), new BigDecimal("1.00"), new BigDecimal("150000"), BigDecimal.ZERO);
        assertThat(result.reason()).isEqualTo(EvBreakevenCalculator.Reason.INSUFFICIENT_DATA);
    }

    @Test
    void evNotActuallyCheaperPerKmIsNegativeSavings() {
        // EV cost per km (3.50) is higher than petrol's (3.00) - never breaks even
        EvBreakevenCalculator.Result result = EvBreakevenCalculator.compute(
                new BigDecimal("3.00"), new BigDecimal("3.50"), new BigDecimal("150000"), new BigDecimal("1000"));
        assertThat(result.reason()).isEqualTo(EvBreakevenCalculator.Reason.NEGATIVE_SAVINGS);
        assertThat(result.savingsPerKm()).isEqualByComparingTo("-0.50");
        assertThat(result.breakevenKm()).isNull();
    }

    @Test
    void zeroOrNegativeEvPriceBreaksEvenImmediately() {
        EvBreakevenCalculator.Result result = EvBreakevenCalculator.compute(
                new BigDecimal("3.00"), new BigDecimal("1.00"), BigDecimal.ZERO, new BigDecimal("1000"));
        assertThat(result.reason()).isNull();
        assertThat(result.breakevenKm()).isEqualByComparingTo("0");
        assertThat(result.breakevenMonths()).isEqualByComparingTo("0");
    }

    @Test
    void computesBreakevenKmAndMonthsFromRealSavings() {
        // savingsPerKm = 3.00 - 1.00 = 2.00; breakevenKm = 150000 / 2.00 = 75000
        // monthlyDistanceKm = 1500 -> breakevenMonths = 75000 / 1500 = 50
        EvBreakevenCalculator.Result result = EvBreakevenCalculator.compute(
                new BigDecimal("3.00"), new BigDecimal("1.00"), new BigDecimal("150000"), new BigDecimal("1500"));
        assertThat(result.reason()).isNull();
        assertThat(result.savingsPerKm()).isEqualByComparingTo("2.00");
        assertThat(result.breakevenKm()).isEqualByComparingTo("75000.00");
        assertThat(result.breakevenMonths()).isEqualByComparingTo("50");
    }

    @Test
    void breakevenKmAndMonthsRoundUpRatherThanUnderstatingTheRequiredDistance() {
        // savingsPerKm = 1.00; breakevenKm = 100000 / 1.00 = 100000.00 (exact)
        // Use a case that doesn't divide evenly to prove CEILING rounding.
        EvBreakevenCalculator.Result result = EvBreakevenCalculator.compute(
                new BigDecimal("2.00"), new BigDecimal("1.00"), new BigDecimal("100000"), new BigDecimal("3000"));
        // breakevenKm = 100000 / 1.00 = 100000.00; breakevenMonths = 100000/3000 = 33.33 -> 34 (ceiling)
        assertThat(result.breakevenKm()).isEqualByComparingTo("100000.00");
        assertThat(result.breakevenMonths()).isEqualByComparingTo("34");
    }
}
