package com.tripmeter.fuel.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FuelPriceResponse(
        String state,
        BigDecimal pricePerLitre,
        LocalDate effectiveDate,
        String source,
        String reason) {
}
