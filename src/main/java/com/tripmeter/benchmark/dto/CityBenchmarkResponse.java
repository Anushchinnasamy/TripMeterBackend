package com.tripmeter.benchmark.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CityBenchmarkResponse(
        String city,
        UUID platformId,
        LocalDate periodStart,
        LocalDate periodEnd,
        String granularity,
        BigDecimal p25NetPerHour,
        BigDecimal p50NetPerHour,
        BigDecimal p75NetPerHour,
        int riderCount,
        String reason) {
}
