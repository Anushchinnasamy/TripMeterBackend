package com.tripmeter.vehicle.dto;

import com.tripmeter.vehicle.VehicleType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateVehicleRequest(
        @NotBlank @Size(max = 80) String nickname,
        @NotBlank @Size(max = 80) String make,
        @NotBlank @Size(max = 80) String model,
        @NotNull VehicleType type,
        @NotBlank @Size(max = 32) String registrationNo,
        @DecimalMin("0") BigDecimal purchasePrice,
        LocalDate purchaseDate,
        @DecimalMin("0") BigDecimal tankCapacityL,
        @DecimalMin("0") BigDecimal batteryKwh,
        @DecimalMin("0") BigDecimal currentOdometer,
        @DecimalMin("0") BigDecimal serviceIntervalKm) {
}
