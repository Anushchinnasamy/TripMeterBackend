package com.tripmeter.loan.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Unlike {@link LoanResponse}, carries the real account number, not the masked display value. */
public record LoanExportDto(
        UUID id,
        UUID vehicleId,
        String lenderName,
        String accountNumber,
        BigDecimal principal,
        BigDecimal annualInterestRate,
        int tenureMonths,
        LocalDate firstEmiDate,
        BigDecimal emiAmount,
        boolean active,
        Instant closedAt,
        List<EmiPaymentResponse> schedule) {
}
