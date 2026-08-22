package com.tripmeter.vehicle.dto;

import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record VehicleResponse(
        UUID id,
        String nickname,
        String make,
        String model,
        VehicleType type,
        String registrationNoMasked,
        BigDecimal purchasePrice,
        LocalDate purchaseDate,
        BigDecimal tankCapacityL,
        BigDecimal batteryKwh,
        BigDecimal currentOdometer,
        BigDecimal serviceIntervalKm,
        BigDecimal lastServiceOdometer,
        LocalDate lastServiceDate,
        boolean active,
        boolean archived,
        ServiceDueResponse serviceDue) {
}
