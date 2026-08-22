package com.tripmeter.fuel.dto;

import com.tripmeter.fuel.ChargeSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ChargeEntryResponse(
        UUID id,
        UUID vehicleId,
        Instant chargedAt,
        BigDecimal odometer,
        BigDecimal unitsKwh,
        BigDecimal tariffPerUnit,
        BigDecimal socBeforePct,
        BigDecimal socAfterPct,
        ChargeSource source,
        UUID clientUuid) {
}
