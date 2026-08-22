package com.tripmeter.shift;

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

@RestController
@RequestMapping("/api/v1/shifts")
@RequiredArgsConstructor
public class ShiftController {

    private final ShiftService shiftService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse create(@CurrentRider UUID riderId, @Valid @RequestBody CreateShiftRequest request) {
        return shiftService.create(riderId, request);
    }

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

    @PatchMapping("/{shiftId}")
    public ShiftResponse supersede(
            @CurrentRider UUID riderId, @PathVariable UUID shiftId, @Valid @RequestBody CreateShiftRequest request) {
        return shiftService.supersede(riderId, shiftId, request);
    }

    @DeleteMapping("/{shiftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentRider UUID riderId, @PathVariable UUID shiftId) {
        shiftService.delete(riderId, shiftId);
    }
}
