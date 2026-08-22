package com.tripmeter.fuel.dto;

import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * {@code unit} is {@code "KM_PER_LITRE"} for a PETROL vehicle or
 * {@code "KM_PER_KWH"} for an EV - {@code rollingValue} and each interval's
 * {@code ratio} are in that unit. A {@code *Reason} field is set (and its
 * paired value left {@code null}) whenever the underlying computation
 * couldn't produce a real number - never a fabricated one.
 */
public record MileageResponse(
        UUID vehicleId,
        VehicleType vehicleType,
        String unit,
        BigDecimal rollingValue,
        String rollingValueReason,
        BigDecimal costPerKm,
        String costPerKmReason,
        String trend,
        List<MileageIntervalResponse> intervals) {
}
