package com.tripmeter.vehicle;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What other features (starting with {@code shift}) are allowed to know
 * about a vehicle, without importing the {@link Vehicle} entity itself.
 */
public interface VehicleQueryService {

    boolean existsForRider(UUID vehicleId, UUID riderId);

    /** Never lowers the odometer - a manually-typed or stale value must never regress it. */
    void bumpOdometerIfHigher(UUID vehicleId, BigDecimal candidateOdometer);

    /** Caller must have already checked {@link #existsForRider} in the same transaction. */
    BigDecimal getCurrentOdometer(UUID vehicleId);

    /** Caller must have already checked {@link #existsForRider} in the same transaction. */
    VehicleType getType(UUID vehicleId);

    /** Caller must have already checked {@link #existsForRider} in the same transaction. Null for a PETROL vehicle. */
    BigDecimal getBatteryKwh(UUID vehicleId);
}
