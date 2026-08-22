package com.tripmeter.monthly;

import com.tripmeter.common.MoneyUtil;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Pure month-over-month net-earnings growth calculation. No Spring
 * dependency, same style as {@code fuel.MileageEngine} - including its own
 * scoped {@link Reason} enum rather than reusing {@code common.ErrorCode}
 * (whose {@code NO_BASELINE}/{@code NEGATIVE_BASELINE}/{@code INSUFFICIENT_DATA}
 * values exist specifically for this kind of "not an error, just nothing to
 * report" response case, returned inline at 200 rather than thrown).
 */
public final class GrowthCalculator {

    private GrowthCalculator() {
    }

    public enum Reason {
        INSUFFICIENT_DATA,
        NO_BASELINE,
        NEGATIVE_BASELINE
    }

    public record Result(BigDecimal growthPercent, Reason reason) {

        public static Result of(BigDecimal growthPercent) {
            return new Result(growthPercent, null);
        }

        public static Result unavailable(Reason reason) {
            return new Result(null, reason);
        }
    }

    public static Result compute(BigDecimal currentNet, BigDecimal previousNet) {
        if (currentNet == null) {
            return Result.unavailable(Reason.INSUFFICIENT_DATA);
        }
        if (previousNet == null) {
            return Result.unavailable(Reason.NO_BASELINE);
        }
        if (previousNet.signum() <= 0) {
            return Result.unavailable(Reason.NEGATIVE_BASELINE);
        }

        BigDecimal delta = currentNet.subtract(previousNet);
        BigDecimal ratio = delta.divide(previousNet, new MathContext(34, RoundingMode.HALF_UP));
        BigDecimal percent = MoneyUtil.percent(ratio.multiply(BigDecimal.valueOf(100)));
        return Result.of(percent);
    }
}
