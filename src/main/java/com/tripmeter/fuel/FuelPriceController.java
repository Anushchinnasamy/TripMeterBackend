package com.tripmeter.fuel;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.FuelPriceResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Fuel Price", description = "Suggested current fuel price for a rider's state, advisory only.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/fuel-price")
@RequiredArgsConstructor
public class FuelPriceController {

    private final FuelPriceService fuelPriceService;

    @Operation(summary = "Suggested current fuel price for this rider's state", description = "Advisory only - "
            + "meant to pre-fill a fuel-entry form's price field, never a substitute for the rider's own entered "
            + "receipt price. Tries a live provider, falls back to the most recent cached price for that state on "
            + "failure, and returns INSUFFICIENT_DATA with neither. NOT_CONFIGURED if the rider hasn't set a state.")
    @GetMapping("/suggested")
    public FuelPriceResponse suggested(@CurrentRider UUID riderId) {
        return fuelPriceService.getSuggestedPrice(riderId);
    }
}
