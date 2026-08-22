package com.tripmeter.expense.dto;

import com.tripmeter.expense.ExpenseCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        UUID vehicleId,
        ExpenseCategory category,
        BigDecimal amount,
        Instant incurredAt,
        String description,
        BigDecimal odometer,
        UUID clientUuid) {
}
