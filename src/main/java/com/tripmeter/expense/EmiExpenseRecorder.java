package com.tripmeter.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The single door {@code loan} uses to write an EMI-category expense when an
 * installment is paid, so its cost flows into net earnings without ever
 * re-entering it by hand. Owned by {@code expense} - same cross-feature
 * pattern as {@code rider}'s RiderProvisioningService - so {@code loan}
 * never imports the {@link Expense} entity directly.
 */
public interface EmiExpenseRecorder {

    UUID recordEmiPayment(UUID riderId, UUID vehicleId, BigDecimal amount, Instant incurredAt, String description);
}
