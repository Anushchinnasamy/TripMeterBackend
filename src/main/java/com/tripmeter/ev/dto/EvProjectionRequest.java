package com.tripmeter.ev.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record EvProjectionRequest(
        @NotNull @Positive BigDecimal evPrice,
        @NotNull @Positive BigDecimal evEfficiencyKmPerKwh,
        @NotNull @DecimalMin("0") BigDecimal electricityTariffPerUnit,
        @NotNull @DecimalMin("0") BigDecimal evMaintenanceRatePerKm) {
}
