package com.tripmeter.expense.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record MaintenanceRateResponse(
        UUID vehicleId,
        BigDecimal ratePerKm,
        boolean estimated,
        BigDecimal totalDistanceKm,
        BigDecimal totalMaintenanceCost) {
}
