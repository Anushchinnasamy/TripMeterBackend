package com.tripmeter.loan.dto;

import java.math.BigDecimal;

public record PrepaymentSimulationResponse(
        int originalTenureMonths,
        BigDecimal originalTotalInterest,
        int revisedTenureMonths,
        BigDecimal revisedTotalInterest,
        BigDecimal interestSaved,
        int monthsSaved) {
}
