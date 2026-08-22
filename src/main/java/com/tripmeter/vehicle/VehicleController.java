package com.tripmeter.vehicle;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.vehicle.dto.CreateVehicleRequest;
import com.tripmeter.vehicle.dto.UpdateVehicleRequest;
import com.tripmeter.vehicle.dto.VehicleResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Vehicles", description = "Vehicle CRUD and service-due tracking.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping
    public List<VehicleResponse> list(
            @CurrentRider UUID riderId,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        return vehicleService.list(riderId, includeArchived);
    }

    @GetMapping("/{vehicleId}")
    public VehicleResponse get(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.get(riderId, vehicleId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateVehicleRequest request) {
        return vehicleService.create(riderId, request);
    }

    @PutMapping("/{vehicleId}")
    public VehicleResponse update(
            @CurrentRider UUID riderId,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody UpdateVehicleRequest request) {
        return vehicleService.update(riderId, vehicleId, request);
    }

    @PostMapping("/{vehicleId}/activate")
    public VehicleResponse activate(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.activate(riderId, vehicleId);
    }

    @PostMapping("/{vehicleId}/archive")
    public VehicleResponse archive(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.archive(riderId, vehicleId);
    }
}
