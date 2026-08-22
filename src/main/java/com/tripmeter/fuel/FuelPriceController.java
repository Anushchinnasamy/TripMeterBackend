package com.tripmeter.fuel;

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

    @GetMapping("/suggested")
    public FuelPriceResponse suggested(@CurrentRider UUID riderId) {
        return fuelPriceService.getSuggestedPrice(riderId);
    }
}
