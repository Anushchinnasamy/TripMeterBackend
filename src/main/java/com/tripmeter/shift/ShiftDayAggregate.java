package com.tripmeter.shift;

import java.math.BigDecimal;

/** Aggregated across every active shift a rider logged on one vehicle for one calendar day. */
public record ShiftDayAggregate(
        BigDecimal gross,
        BigDecimal tips,
        BigDecimal distanceKm,
        BigDecimal hours,
        int ordersCount,
        int shiftCount) {

    public static ShiftDayAggregate empty() {
        return new ShiftDayAggregate(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0, 0);
    }
}
