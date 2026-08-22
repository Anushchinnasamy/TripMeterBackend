package com.tripmeter.earnings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DailySummaryResponse(
        UUID vehicleId,
        LocalDate summaryDate,
        BigDecimal gross,
        BigDecimal tips,
        BigDecimal variableCost,
        BigDecimal fixedCostAllocated,
        BigDecimal net,
        BigDecimal distanceKm,
        BigDecimal hours,
        int ordersCount,
        BigDecimal netPerHour,
        BigDecimal costPerKm) {
}
