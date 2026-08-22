package com.tripmeter.expense.dto;

import com.tripmeter.expense.ExpenseCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateExpenseRequest(
        UUID vehicleId,
        @NotNull ExpenseCategory category,
        @NotNull @DecimalMin("0") BigDecimal amount,
        @NotNull Instant incurredAt,
        String description,
        BigDecimal odometer,
        @NotNull UUID clientUuid) {
}
