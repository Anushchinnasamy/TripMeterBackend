package com.tripmeter.vehicle.dto;

import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Unlike {@link VehicleResponse}, carries the real registration number, not the masked display value. */
public record VehicleExportDto(
        UUID id,
        String nickname,
        String make,
        String model,
        VehicleType type,
        String registrationNo,
        BigDecimal purchasePrice,
        LocalDate purchaseDate,
        BigDecimal tankCapacityL,
        BigDecimal batteryKwh,
        BigDecimal currentOdometer,
        boolean active,
        boolean archived) {
}
