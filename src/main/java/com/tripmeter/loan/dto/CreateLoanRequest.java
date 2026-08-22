package com.tripmeter.loan.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateLoanRequest(
        UUID vehicleId,
        @NotBlank String lenderName,
        @NotBlank String accountNumber,
        @NotNull @Positive BigDecimal principal,
        @NotNull @DecimalMin("0") BigDecimal annualInterestRate,
        @Min(1) int tenureMonths,
        @NotNull LocalDate firstEmiDate,
        /** If omitted, the standard reducing-balance EMI is computed and used. */
        BigDecimal emiAmount) {
}
