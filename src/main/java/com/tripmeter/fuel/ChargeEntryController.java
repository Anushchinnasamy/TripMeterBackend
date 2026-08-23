package com.tripmeter.fuel;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.fuel.dto.ChargeEntryResponse;
import com.tripmeter.fuel.dto.CreateChargeEntryRequest;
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

@Tag(name = "Charge Entries", description = "EV charging session entries.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/charge-entries")
@RequiredArgsConstructor
public class ChargeEntryController {

    private final ChargeEntryService chargeEntryService;

    @Operation(summary = "List charge entries for one vehicle")
    @GetMapping
    public List<ChargeEntryResponse> list(@CurrentRider UUID riderId, @RequestParam UUID vehicleId) {
        return chargeEntryService.list(riderId, vehicleId);
    }

    @Operation(summary = "Log a charging session", description = "unitsKwh is the rider's metered grid units for "
            + "this charge (used directly by EfficiencyEngine, skipping the charging-loss estimate) - not the "
            + "vehicle's total battery capacity.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChargeEntryResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateChargeEntryRequest request) {
        return chargeEntryService.create(riderId, request);
    }

    @Operation(summary = "Delete a charge entry")
    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID entryId) {
        chargeEntryService.delete(riderId, entryId);
    }
}
