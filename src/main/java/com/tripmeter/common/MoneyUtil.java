package com.tripmeter.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Single rounding policy for the whole app: HALF_UP at the scale appropriate
 * to the quantity. Never use {@code double} for money, distance, fuel or percentages.
 */
public final class MoneyUtil {

    public static final int MONEY_SCALE = 2;
    public static final int DISTANCE_SCALE = 2;
    public static final int VOLUME_SCALE = 3;
    public static final int PERCENT_SCALE = 2;

    private MoneyUtil() {
    }

    public static BigDecimal money(BigDecimal value) {
        return scale(value, MONEY_SCALE);
    }

    public static BigDecimal distance(BigDecimal value) {
        return scale(value, DISTANCE_SCALE);
    }

    public static BigDecimal volume(BigDecimal value) {
        return scale(value, VOLUME_SCALE);
    }

    public static BigDecimal percent(BigDecimal value) {
        return scale(value, PERCENT_SCALE);
    }

    public static BigDecimal scale(BigDecimal value, int scale) {
        if (value == null) {
            return null;
        }
        return value.setScale(scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal safeDivide(BigDecimal numerator, BigDecimal denominator, int scale) {
        if (numerator == null || denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return numerator.divide(denominator, scale, RoundingMode.HALF_UP);
    }
}
