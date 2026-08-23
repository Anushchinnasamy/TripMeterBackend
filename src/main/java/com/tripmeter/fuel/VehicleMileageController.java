package com.tripmeter.fuel;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.MileageResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Mileage", description = "Tank-to-tank mileage / EV efficiency and trend for one vehicle.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/mileage")
@RequiredArgsConstructor
public class VehicleMileageController {

    private final VehicleMileageService vehicleMileageService;

    @Operation(summary = "Rolling mileage/efficiency, trend, and cost-per-km", description = "PETROL vehicles: "
            + "distance-weighted km/l over the last 5 tank-to-tank intervals. EV vehicles: km/kWh from charge "
            + "sessions. Fewer than 2 valid intervals returns INSUFFICIENT_DATA rather than a fabricated number.")
    @GetMapping
    public MileageResponse getMileage(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleMileageService.getMileage(riderId, vehicleId);
    }
}
