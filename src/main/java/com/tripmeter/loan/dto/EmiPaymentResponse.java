package com.tripmeter.loan.dto;

import com.tripmeter.loan.EmiStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record EmiPaymentResponse(
        UUID id,
        int installmentNo,
        LocalDate dueDate,
        BigDecimal emiAmount,
        BigDecimal principalComponent,
        BigDecimal interestComponent,
        BigDecimal outstandingAfter,
        EmiStatus status,
        Instant paidAt,
        BigDecimal paidAmount) {
}
