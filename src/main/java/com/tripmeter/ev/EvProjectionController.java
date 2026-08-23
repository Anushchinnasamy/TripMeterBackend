package com.tripmeter.ev;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.ev.dto.EvProjectionRequest;
import com.tripmeter.ev.dto.EvProjectionResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "EV Projection", description = "Breakeven projection for switching a petrol vehicle to electric.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}/ev-projection")
@RequiredArgsConstructor
public class EvProjectionController {

    private final EvProjectionService evProjectionService;

    @Operation(summary = "Project EV breakeven against this (owned, PETROL) vehicle", description =
            "vehicleId must be a PETROL vehicle the rider owns - projecting from an already-owned EV isn't a "
            + "breakeven question. The candidate EV's price/efficiency/tariff/maintenance-rate are all rider-supplied "
            + "(this vehicle isn't owned yet, so there's no logged history to derive them from). Returns "
            + "NEGATIVE_SAVINGS, never a negative/infinite number, if the candidate would never break even.")
    @ApiResponse(responseCode = "200", content = @Content(examples = @ExampleObject(value = """
            {"currentVehicleId":"3fa85f64-5717-4562-b3fc-2c963f66afa6","currentCostPerKm":3.00,\
            "projectedEvCostPerKm":0.41,"savingsPerKm":2.59,"evPrice":145000,"monthlyDistanceKm":1600,\
            "breakevenKm":55985,"breakevenMonths":35,"reason":null}""")))
    @PostMapping
    public EvProjectionResponse project(
            @CurrentRider UUID riderId, @PathVariable UUID vehicleId, @Valid @RequestBody EvProjectionRequest request) {
        return evProjectionService.project(riderId, vehicleId, request);
    }
}
