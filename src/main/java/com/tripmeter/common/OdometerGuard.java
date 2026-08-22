package com.tripmeter.common;

import java.math.BigDecimal;

/** Shared by every feature that logs an odometer reading against a vehicle (fuel, charge, shift, expense). */
public final class OdometerGuard {

    private OdometerGuard() {
    }

    public static void requireNotBelowCurrent(BigDecimal candidateOdometer, BigDecimal currentOdometer) {
        if (candidateOdometer.compareTo(currentOdometer) < 0) {
            throw new BusinessException(ErrorCode.ODOMETER_REGRESSION,
                    "Odometer reading is lower than the vehicle's recorded value");
        }
    }
}
