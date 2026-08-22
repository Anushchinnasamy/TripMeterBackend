package com.tripmeter.fuel;

import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.MileageResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/mileage")
@RequiredArgsConstructor
public class VehicleMileageController {

    private final VehicleMileageService vehicleMileageService;

    @GetMapping
    public MileageResponse getMileage(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleMileageService.getMileage(riderId, vehicleId);
    }
}
