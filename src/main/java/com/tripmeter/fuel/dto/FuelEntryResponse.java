package com.tripmeter.fuel.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record FuelEntryResponse(
        UUID id,
        UUID vehicleId,
        Instant filledAt,
        BigDecimal odometer,
        BigDecimal litres,
        BigDecimal pricePerLitre,
        BigDecimal totalAmount,
        boolean tankFull,
        String stationName,
        UUID clientUuid) {
}
