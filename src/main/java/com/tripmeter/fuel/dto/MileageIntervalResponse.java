package com.tripmeter.fuel.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record MileageIntervalResponse(
        Instant fromAt, Instant toAt, BigDecimal distanceKm, BigDecimal quantityConsumed, BigDecimal ratio) {
}
