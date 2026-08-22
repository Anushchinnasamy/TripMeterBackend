package com.tripmeter.fuel;

import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.FuelPriceResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
