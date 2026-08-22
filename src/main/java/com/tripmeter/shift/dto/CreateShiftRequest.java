package com.tripmeter.shift.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateShiftRequest(
        @NotNull UUID vehicleId,
        @NotNull UUID platformId,
        @NotNull Instant startedAt,
        @NotNull Instant endedAt,
        @NotNull @DecimalMin("0") BigDecimal grossEarnings,
        @DecimalMin("0") BigDecimal tips,
        @Min(0) Integer ordersCount,
        @NotNull @DecimalMin("0") BigDecimal startOdometer,
        @NotNull @DecimalMin("0") BigDecimal endOdometer,
        @Size(max = 500) String notes,
        @NotNull UUID clientUuid) {
}
