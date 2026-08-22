package com.tripmeter.monthly.dto;

import com.tripmeter.monthly.MonthlyEntrySource;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public record MonthlyEntryResponse(
        UUID id,
        YearMonth yearMonth,
        MonthlyEntrySource source,
        BigDecimal grossEarnings,
        BigDecimal totalExpenses,
        BigDecimal netEarnings,
        int workingDays,
        BigDecimal totalKm,
        BigDecimal totalHours,
        String note) {
}
