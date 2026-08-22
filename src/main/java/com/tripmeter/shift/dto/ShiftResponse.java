package com.tripmeter.shift.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ShiftResponse(
        UUID id,
        UUID vehicleId,
        UUID platformId,
        Instant startedAt,
        Instant endedAt,
        BigDecimal grossEarnings,
        BigDecimal tips,
        int ordersCount,
        BigDecimal startOdometer,
        BigDecimal endOdometer,
        String notes,
        UUID clientUuid,
        UUID supersededBy) {
}
