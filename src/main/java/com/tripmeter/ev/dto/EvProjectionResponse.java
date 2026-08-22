package com.tripmeter.ev.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record EvProjectionResponse(
        UUID currentVehicleId,
        BigDecimal currentCostPerKm,
        BigDecimal projectedEvCostPerKm,
        BigDecimal savingsPerKm,
        BigDecimal evPrice,
        BigDecimal monthlyDistanceKm,
        BigDecimal breakevenKm,
        BigDecimal breakevenMonths,
        String reason) {
}
