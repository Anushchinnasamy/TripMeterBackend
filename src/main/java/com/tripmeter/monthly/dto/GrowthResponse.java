package com.tripmeter.monthly.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

public record GrowthResponse(
        YearMonth yearMonth,
        BigDecimal currentNetEarnings,
        BigDecimal previousNetEarnings,
        BigDecimal growthPercent,
        String reason) {
}
