package com.tripmeter.vehicle.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Full-replace (PUT). {@code type} is deliberately absent - a vehicle's fuel
 * type never changes after creation, only which of tank/battery fields apply.
 */
public record UpdateVehicleRequest(
        @NotBlank @Size(max = 80) String nickname,
        @NotBlank @Size(max = 80) String make,
        @NotBlank @Size(max = 80) String model,
        @NotBlank @Size(max = 32) String registrationNo,
        @DecimalMin("0") BigDecimal purchasePrice,
        LocalDate purchaseDate,
        @DecimalMin("0") BigDecimal tankCapacityL,
        @DecimalMin("0") BigDecimal batteryKwh,
        @DecimalMin("0") BigDecimal currentOdometer,
        @DecimalMin("0") BigDecimal serviceIntervalKm,
        BigDecimal lastServiceOdometer,
        LocalDate lastServiceDate) {
}
