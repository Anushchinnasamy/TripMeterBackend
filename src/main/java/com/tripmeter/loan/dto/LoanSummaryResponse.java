package com.tripmeter.loan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LoanSummaryResponse(
        BigDecimal emiAmount,
        BigDecimal totalInterestPayable,
        BigDecimal interestPaidToDate,
        BigDecimal outstandingPrincipal,
        int installmentsRemaining,
        LocalDate nextDueDate,
        BigDecimal percentRepaid) {
}
