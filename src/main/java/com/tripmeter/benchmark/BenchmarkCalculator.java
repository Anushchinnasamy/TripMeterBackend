package com.tripmeter.benchmark;

import com.tripmeter.common.MoneyUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure percentile math (linear interpolation between ranks, the same
 * definition Excel's {@code PERCENTILE.INC} and numpy's default use) plus
 * the k-anonymity cohort floor, kept separate from any Spring/DB concern so
 * both are directly unit-testable, same shape as {@code fuel.MileageEngine}.
 *
 * <p><b>k-anonymity threshold decided and documented, not quoted:</b> CLAUDE.md
 * names "benchmark k-anonymity" as a required behavior, but the copy
 * available at this point in the build doesn't give a specific minimum
 * cohort size. {@code MIN_COHORT_SIZE = 5} is a commonly cited small-cell
 * suppression floor for this kind of aggregate - conservative enough that a
 * published percentile can't be reverse-engineered to point at one or two
 * identifiable riders, without requiring an unrealistically large city+platform
 * cohort before any benchmark is ever shown. Worth a re-check if the
 * original wording becomes available.
 */
public final class BenchmarkCalculator {

    public static final int MIN_COHORT_SIZE = 5;

    private BenchmarkCalculator() {
    }

    public static boolean meetsKAnonymity(int riderCount) {
        return riderCount >= MIN_COHORT_SIZE;
    }

    /** {@code sortedAscending} must already be sorted ascending and non-empty. */
    public static BigDecimal percentile(List<BigDecimal> sortedAscending, int p) {
        int n = sortedAscending.size();
        if (n == 1) {
            return MoneyUtil.money(sortedAscending.get(0));
        }

        BigDecimal rank = BigDecimal.valueOf(p)
                .multiply(BigDecimal.valueOf(n - 1))
                .divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        int lowerIndex = rank.setScale(0, RoundingMode.FLOOR).intValue();
        int upperIndex = rank.setScale(0, RoundingMode.CEILING).intValue();
        if (lowerIndex == upperIndex) {
            return MoneyUtil.money(sortedAscending.get(lowerIndex));
        }

        BigDecimal fraction = rank.subtract(BigDecimal.valueOf(lowerIndex));
        BigDecimal lowerValue = sortedAscending.get(lowerIndex);
        BigDecimal upperValue = sortedAscending.get(upperIndex);
        return MoneyUtil.money(lowerValue.add(upperValue.subtract(lowerValue).multiply(fraction)));
    }
}
