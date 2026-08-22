package com.tripmeter.benchmark;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BenchmarkCalculatorTest {

    @Test
    void kAnonymityRequiresAtLeastFiveRiders() {
        assertThat(BenchmarkCalculator.meetsKAnonymity(4)).isFalse();
        assertThat(BenchmarkCalculator.meetsKAnonymity(5)).isTrue();
        assertThat(BenchmarkCalculator.meetsKAnonymity(10)).isTrue();
    }

    @Test
    void singleValueCohortReturnsThatValueForEveryPercentile() {
        List<BigDecimal> values = List.of(new BigDecimal("50.00"));
        assertThat(BenchmarkCalculator.percentile(values, 25)).isEqualByComparingTo("50.00");
        assertThat(BenchmarkCalculator.percentile(values, 50)).isEqualByComparingTo("50.00");
        assertThat(BenchmarkCalculator.percentile(values, 75)).isEqualByComparingTo("50.00");
    }

    @Test
    void medianOfFiveEvenlySpacedValuesIsTheMiddleValue() {
        List<BigDecimal> values = List.of(
                new BigDecimal("10.00"), new BigDecimal("20.00"), new BigDecimal("30.00"),
                new BigDecimal("40.00"), new BigDecimal("50.00"));
        assertThat(BenchmarkCalculator.percentile(values, 50)).isEqualByComparingTo("30.00");
        // p25 rank = 25*(5-1)/100 = 1.0 -> exactly index 1 -> 20.00
        assertThat(BenchmarkCalculator.percentile(values, 25)).isEqualByComparingTo("20.00");
        // p75 rank = 75*4/100 = 3.0 -> exactly index 3 -> 40.00
        assertThat(BenchmarkCalculator.percentile(values, 75)).isEqualByComparingTo("40.00");
    }

    @Test
    void interpolatesBetweenRanksWhenTheExactRankIsFractional() {
        // n=4: p50 rank = 50*3/100 = 1.5 -> interpolate between index 1 (20) and index 2 (30) -> 25.00
        List<BigDecimal> values = List.of(
                new BigDecimal("10.00"), new BigDecimal("20.00"), new BigDecimal("30.00"), new BigDecimal("40.00"));
        assertThat(BenchmarkCalculator.percentile(values, 50)).isEqualByComparingTo("25.00");
    }
}
