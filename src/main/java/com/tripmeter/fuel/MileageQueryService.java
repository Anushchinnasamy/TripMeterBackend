package com.tripmeter.fuel;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The narrow read surface {@code earnings} needs from {@code fuel} - just the
 * current rolling cost-per-km, not the full mileage report ({@code trend},
 * per-interval history) that {@code VehicleMileageService.getMileage} returns
 * for the dashboard. Same cross-feature pattern as {@code shift.ShiftQueryService}.
 */
public interface MileageQueryService {

    /** Current rolling fuel/charging cost per km for this vehicle, or {@code null} if there isn't enough data yet. */
    BigDecimal getCostPerKm(UUID vehicleId);
}
