package com.tripmeter.shift;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.shift.dto.CreateShiftRequest;
import com.tripmeter.shift.dto.ShiftPageResponse;
import com.tripmeter.shift.dto.ShiftResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Shifts", description = "Log and query shift sessions - the raw activity record everything else derives from.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/shifts")
@RequiredArgsConstructor
public class ShiftController {

    private final ShiftService shiftService;

    @Operation(summary = "Log a shift", description = "The raw fact every derived figure (net earnings, "
            + "cost-per-km, growth) traces back to. clientUuid makes this idempotent - retrying the same shift "
            + "after a dropped response (or an offline-sync replay) returns the original, not a duplicate.")
    @ApiResponse(responseCode = "201", content = @Content(examples = @ExampleObject(value = """
            {"id":"3fa85f64-5717-4562-b3fc-2c963f66afa6","vehicleId":"...","platformId":"...",\
            "startTime":"2026-08-20T09:00:00Z","endTime":"2026-08-20T16:30:00Z","startOdometer":12500.0,\
            "endOdometer":12612.4,"grossEarnings":1450.00}""")))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateShiftRequest request) {
        return shiftService.create(riderId, request);
    }

    @Operation(summary = "List shifts, cursor-paginated", description = "Filterable by vehicle, platform, and "
            + "date range. Pass the previous page's nextCursor to continue.")
    @GetMapping
    public ShiftPageResponse list(
            @CurrentRider UUID riderId,
            @RequestParam(required = false) UUID vehicleId,
            @RequestParam(required = false) UUID platformId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit) {
        return shiftService.list(riderId, vehicleId, platformId, from, to, cursor, limit);
    }

    @Operation(summary = "Correct a shift", description = "Supersedes the original rather than mutating it in "
            + "place - raw entries are immutable, so a correction creates a new row and soft-deletes the old one, "
            + "preserving the audit trail.")
    @PatchMapping("/{shiftId}")
    public ShiftResponse supersede(
            @CurrentRider UUID riderId, @PathVariable UUID shiftId, @Valid @RequestBody CreateShiftRequest request) {
        return shiftService.supersede(riderId, shiftId, request);
    }

    @Operation(summary = "Delete a shift", description = "Soft-delete - the row is retained but excluded from "
            + "every derived calculation going forward.")
    @DeleteMapping("/{shiftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID shiftId) {
        shiftService.delete(riderId, shiftId);
    }
}
