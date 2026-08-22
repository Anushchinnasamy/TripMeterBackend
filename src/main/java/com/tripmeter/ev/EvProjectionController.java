package com.tripmeter.ev;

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

    @PostMapping
    public EvProjectionResponse project(
            @CurrentRider UUID riderId, @PathVariable UUID vehicleId, @Valid @RequestBody EvProjectionRequest request) {
        return evProjectionService.project(riderId, vehicleId, request);
    }
}
