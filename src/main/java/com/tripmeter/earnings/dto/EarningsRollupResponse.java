package com.tripmeter.earnings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EarningsRollupResponse(
        LocalDate from,
        LocalDate to,
        BigDecimal gross,
        BigDecimal tips,
        BigDecimal variableCost,
        BigDecimal fixedCostAllocated,
        BigDecimal net,
        BigDecimal distanceKm,
        BigDecimal hours,
        int ordersCount,
        BigDecimal netPerHour,
        BigDecimal costPerKm,
        int daysWorked) {
}
