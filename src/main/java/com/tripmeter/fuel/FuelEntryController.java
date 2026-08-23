package com.tripmeter.fuel;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.CreateFuelEntryRequest;
import com.tripmeter.fuel.dto.FuelEntryResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Fuel Entries", description = "Petrol/diesel fill-up entries.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/fuel-entries")
@RequiredArgsConstructor
public class FuelEntryController {

    private final FuelEntryService fuelEntryService;

    @Operation(summary = "List fuel entries for one vehicle")
    @GetMapping
    public List<FuelEntryResponse> list(@CurrentRider UUID riderId, @RequestParam UUID vehicleId) {
        return fuelEntryService.list(riderId, vehicleId);
    }

    @Operation(summary = "Log a fill-up", description = "Only a pair of consecutive isTankFull=true entries "
            + "yields a valid mileage interval - a partial fill between them just adds its litres to the "
            + "denominator of the next full-tank interval.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FuelEntryResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateFuelEntryRequest request) {
        return fuelEntryService.create(riderId, request);
    }

    @Operation(summary = "Delete a fuel entry")
    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID entryId) {
        fuelEntryService.delete(riderId, entryId);
    }
}
