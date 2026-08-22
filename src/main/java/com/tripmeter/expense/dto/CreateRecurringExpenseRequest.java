package com.tripmeter.expense.dto;

import com.tripmeter.expense.ExpenseCategory;
import com.tripmeter.expense.RecurringPeriod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateRecurringExpenseRequest(
        UUID vehicleId,
        @NotNull ExpenseCategory category,
        @NotNull @DecimalMin("0") BigDecimal amount,
        @NotNull RecurringPeriod period,
        @NotNull LocalDate startDate,
        LocalDate endDate) {
}
