package com.tripmeter.platform;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.platform.dto.CreatePlatformRequest;
import com.tripmeter.platform.dto.PlatformResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Platforms", description = "Gig platforms (Swiggy, Zomato, Rapido, ...) a rider drives for, including custom ones.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/platforms")
@RequiredArgsConstructor
public class PlatformController {

    private final PlatformService platformService;

    @Operation(summary = "List usable platforms", description = "Every system platform (Swiggy, Zomato, Rapido, "
            + "...) plus this rider's own custom ones - the full set of platformId values valid for logging a shift.")
    @GetMapping
    public List<PlatformResponse> list(@CurrentRider UUID riderId) {
        return platformService.list(riderId);
    }

    @Operation(summary = "Add a custom platform", description = "For a gig platform not in the seeded system "
            + "list - visible only to the rider who created it.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlatformResponse createCustom(@CurrentRider UUID riderId, @Valid @RequestBody CreatePlatformRequest request) {
        return platformService.createCustom(riderId, request);
    }
}
