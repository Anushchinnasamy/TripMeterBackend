package com.tripmeter.vehicle;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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

    @Operation(summary = "List this rider's vehicles", description = "Archived vehicles are excluded by default.")
    @GetMapping
    public List<VehicleResponse> list(
            @CurrentRider UUID riderId,
            @Parameter(description = "Include archived vehicles too") @RequestParam(defaultValue = "false") boolean includeArchived) {
        return vehicleService.list(riderId, includeArchived);
    }

    @Operation(summary = "Get one vehicle")
    @GetMapping("/{vehicleId}")
    public VehicleResponse get(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.get(riderId, vehicleId);
    }

    @Operation(summary = "Add a vehicle", description = "registrationNo is encrypted at rest and returned masked "
            + "everywhere except the data-export endpoint. tankCapacityL applies to PETROL, batteryKwh to EV.")
    @ApiResponse(responseCode = "201", content = @Content(examples = @ExampleObject(value = """
            {"id":"3fa85f64-5717-4562-b3fc-2c963f66afa6","nickname":"Activa","make":"Honda","model":"Activa 6G",\
            "type":"PETROL","registrationNoMasked":"TN07 ****1234","tankCapacityL":5.3,"currentOdometer":8000,\
            "active":true,"archived":false}""")))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateVehicleRequest request) {
        return vehicleService.create(riderId, request);
    }

    @Operation(summary = "Update a vehicle's details")
    @PutMapping("/{vehicleId}")
    public VehicleResponse update(
            @CurrentRider UUID riderId,
            @PathVariable UUID vehicleId,
            @Valid @RequestBody UpdateVehicleRequest request) {
        return vehicleService.update(riderId, vehicleId, request);
    }

    @Operation(summary = "Reactivate an archived vehicle")
    @PostMapping("/{vehicleId}/activate")
    public VehicleResponse activate(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.activate(riderId, vehicleId);
    }

    @Operation(summary = "Archive a vehicle", description = "Hides it from the default list without deleting its "
            + "history - shifts/fuel entries/expenses already logged against it are untouched.")
    @PostMapping("/{vehicleId}/archive")
    public VehicleResponse archive(@CurrentRider UUID riderId, @PathVariable UUID vehicleId) {
        return vehicleService.archive(riderId, vehicleId);
    }
}
