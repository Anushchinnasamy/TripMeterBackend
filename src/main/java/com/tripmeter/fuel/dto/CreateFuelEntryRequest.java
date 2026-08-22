package com.tripmeter.fuel.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateFuelEntryRequest(
        @NotNull UUID vehicleId,
        @NotNull Instant filledAt,
        @NotNull @DecimalMin("0") BigDecimal odometer,
        @NotNull @Positive BigDecimal litres,
        @NotNull @DecimalMin("0") BigDecimal pricePerLitre,
        @NotNull @DecimalMin("0") BigDecimal totalAmount,
        @NotNull Boolean isTankFull,
        @Size(max = 120) String stationName,
        @NotNull UUID clientUuid) {
}
