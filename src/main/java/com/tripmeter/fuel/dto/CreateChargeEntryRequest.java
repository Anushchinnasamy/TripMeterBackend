package com.tripmeter.fuel.dto;

import com.tripmeter.fuel.ChargeSource;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateChargeEntryRequest(
        @NotNull UUID vehicleId,
        @NotNull Instant chargedAt,
        @NotNull @DecimalMin("0") BigDecimal odometer,
        @NotNull @Positive BigDecimal unitsKwh,
        @NotNull @DecimalMin("0") BigDecimal tariffPerUnit,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal socBeforePct,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal socAfterPct,
        @NotNull ChargeSource source,
        @NotNull UUID clientUuid) {
}
