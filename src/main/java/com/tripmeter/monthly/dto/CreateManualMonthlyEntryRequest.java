package com.tripmeter.monthly.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public record CreateManualMonthlyEntryRequest(
        @NotNull YearMonth yearMonth,
        @NotNull @PositiveOrZero BigDecimal grossEarnings,
        @NotNull @PositiveOrZero BigDecimal totalExpenses,
        @NotNull BigDecimal netEarnings,
        int workingDays,
        BigDecimal totalKm,
        BigDecimal totalHours,
        String note,
        @NotNull UUID clientUuid) {
}
