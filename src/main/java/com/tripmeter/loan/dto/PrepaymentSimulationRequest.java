package com.tripmeter.loan.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PrepaymentSimulationRequest(@Min(1) int month, @NotNull @Positive BigDecimal amount) {
}
