package com.tripmeter.expense;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.expense.dto.MaintenanceRateResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Maintenance Rate", description = "Per-km maintenance cost rate for one vehicle.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/maintenance-rate")
@RequiredArgsConstructor
public class VehicleMaintenanceRateController {

    private final MaintenanceRateCalculator maintenanceRateCalculator;
    private final VehicleQueryService vehicleQueryService;

    @GetMapping
    public MaintenanceRateResponse get(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        if (!vehicleQueryService.existsForRider(vehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
        return maintenanceRateCalculator.calculate(vehicleId);
    }
}
