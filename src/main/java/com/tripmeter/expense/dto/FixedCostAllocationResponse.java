package com.tripmeter.expense.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

public record FixedCostAllocationResponse(
        YearMonth yearMonth,
        BigDecimal totalFixedCosts,
        int workingDays,
        BigDecimal perDayAllocation) {
}
