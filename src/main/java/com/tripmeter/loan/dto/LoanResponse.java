package com.tripmeter.loan.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LoanResponse(
        UUID id,
        UUID vehicleId,
        String lenderName,
        String accountNumberMasked,
        BigDecimal principal,
        BigDecimal annualInterestRate,
        int tenureMonths,
        LocalDate firstEmiDate,
        BigDecimal emiAmount,
        boolean active,
        Instant closedAt) {
}
