package com.tripmeter.expense.dto;

import com.tripmeter.expense.ExpenseCategory;
import com.tripmeter.expense.RecurringPeriod;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record RecurringExpenseResponse(
        UUID id,
        UUID vehicleId,
        ExpenseCategory category,
        BigDecimal amount,
        RecurringPeriod period,
        LocalDate startDate,
        LocalDate endDate,
        boolean active) {
}
