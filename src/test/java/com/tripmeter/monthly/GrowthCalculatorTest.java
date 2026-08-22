package com.tripmeter.monthly;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class GrowthCalculatorTest {

    @Test
    void currentMonthMissingIsInsufficientData() {
        GrowthCalculator.Result result = GrowthCalculator.compute(null, new BigDecimal("1000"));
        assertThat(result.growthPercent()).isNull();
        assertThat(result.reason()).isEqualTo(GrowthCalculator.Reason.INSUFFICIENT_DATA);
    }

    @Test
    void noPreviousMonthAtAllIsNoBaseline() {
        GrowthCalculator.Result result = GrowthCalculator.compute(new BigDecimal("1000"), null);
        assertThat(result.growthPercent()).isNull();
        assertThat(result.reason()).isEqualTo(GrowthCalculator.Reason.NO_BASELINE);
    }

    @Test
    void zeroOrNegativePreviousMonthIsNegativeBaseline() {
        assertThat(GrowthCalculator.compute(new BigDecimal("1000"), BigDecimal.ZERO).reason())
                .isEqualTo(GrowthCalculator.Reason.NEGATIVE_BASELINE);
        assertThat(GrowthCalculator.compute(new BigDecimal("1000"), new BigDecimal("-50")).reason())
                .isEqualTo(GrowthCalculator.Reason.NEGATIVE_BASELINE);
    }

    @Test
    void positiveGrowthIsComputedAsAPercentage() {
        // 1200 vs 1000 -> +20%
        GrowthCalculator.Result result = GrowthCalculator.compute(new BigDecimal("1200"), new BigDecimal("1000"));
        assertThat(result.reason()).isNull();
        assertThat(result.growthPercent()).isEqualByComparingTo("20.00");
    }

    @Test
    void negativeGrowthIsComputedAsANegativePercentage() {
        // 800 vs 1000 -> -20%
        GrowthCalculator.Result result = GrowthCalculator.compute(new BigDecimal("800"), new BigDecimal("1000"));
        assertThat(result.reason()).isNull();
        assertThat(result.growthPercent()).isEqualByComparingTo("-20.00");
    }
}
