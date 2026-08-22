package com.tripmeter.document;

import com.tripmeter.common.IndiaTime;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class DocumentExpiryCalculator {

    private static final long EXPIRING_SOON_THRESHOLD_DAYS = 30;

    private DocumentExpiryCalculator() {
    }

    /** Documents without an expiry date (e.g. a masked Aadhaar upload) are always VALID with no days-remaining figure. */
    public static DocumentExpiryStatus status(LocalDate expiryDate) {
        if (expiryDate == null) {
            return DocumentExpiryStatus.VALID;
        }
        long daysRemaining = daysRemaining(expiryDate);
        if (daysRemaining < 0) {
            return DocumentExpiryStatus.EXPIRED;
        }
        if (daysRemaining <= EXPIRING_SOON_THRESHOLD_DAYS) {
            return DocumentExpiryStatus.EXPIRING_SOON;
        }
        return DocumentExpiryStatus.VALID;
    }

    /** {@code null} when there is no expiry date to count down to. */
    public static Long daysRemainingOrNull(LocalDate expiryDate) {
        return expiryDate == null ? null : daysRemaining(expiryDate);
    }

    private static long daysRemaining(LocalDate expiryDate) {
        return ChronoUnit.DAYS.between(IndiaTime.today(), expiryDate);
    }
}
