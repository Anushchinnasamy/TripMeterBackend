package com.tripmeter.vehicle;

import com.tripmeter.vehicle.dto.ServiceDueResponse;
import java.math.BigDecimal;

/**
 * {@code km_since_service = current_odometer - last_service_odometer}
 * {@code km_to_service = service_interval_km - km_since_service}
 * Warns under 500 km remaining, alerts once overdue (negative remaining).
 */
public final class ServiceDueCalculator {

    private static final BigDecimal WARNING_THRESHOLD_KM = BigDecimal.valueOf(500);

    private ServiceDueCalculator() {
    }

    /** Returns {@code null} when service tracking hasn't been configured yet (no interval or baseline). */
    public static ServiceDueResponse compute(BigDecimal currentOdometer, BigDecimal lastServiceOdometer, BigDecimal serviceIntervalKm) {
        if (lastServiceOdometer == null || serviceIntervalKm == null) {
            return null;
        }
        BigDecimal kmSinceService = currentOdometer.subtract(lastServiceOdometer);
        BigDecimal kmToService = serviceIntervalKm.subtract(kmSinceService);

        ServiceDueStatus status;
        if (kmToService.signum() < 0) {
            status = ServiceDueStatus.ALERT;
        } else if (kmToService.compareTo(WARNING_THRESHOLD_KM) < 0) {
            status = ServiceDueStatus.WARNING;
        } else {
            status = ServiceDueStatus.OK;
        }

        return new ServiceDueResponse(kmSinceService, kmToService, status);
    }
}
