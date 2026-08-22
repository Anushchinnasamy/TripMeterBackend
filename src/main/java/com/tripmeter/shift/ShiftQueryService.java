package com.tripmeter.shift;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

/**
 * The narrow read surface {@code expense} (fixed-cost allocation's working-day
 * divisor) needs from {@code shift}, without importing the {@link Shift} entity
 * directly - same cross-feature pattern as {@code vehicle.VehicleQueryService}
 * and {@code platform.PlatformQueryService}.
 */
public interface ShiftQueryService {

    /** Distinct calendar dates (Asia/Kolkata) on which the rider logged at least one active shift in the given month. */
    Set<LocalDate> getDistinctShiftDatesInMonth(UUID riderId, YearMonth yearMonth);

    /** Total distance (km) across every active shift ever logged for this vehicle. */
    BigDecimal getTotalDistanceForVehicle(UUID vehicleId);
}
