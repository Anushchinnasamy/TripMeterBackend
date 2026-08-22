package com.tripmeter.loan;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The narrow read surface {@code expense} (fixed-cost allocation) needs from
 * {@code loan}, without importing the {@link Loan} entity directly - same
 * cross-feature pattern as {@code shift.ShiftQueryService}.
 */
public interface LoanQueryService {

    /** Sum of {@code emiAmount} across every active (not closed) loan for this rider. */
    BigDecimal getTotalActiveEmiAmount(UUID riderId);
}
