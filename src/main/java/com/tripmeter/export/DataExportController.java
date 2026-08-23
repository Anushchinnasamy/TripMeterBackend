package com.tripmeter.export;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.export.dto.DataExportResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Data Export", description = "Full data export and account deletion (data portability and the right to erasure).")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/me/export")
@RequiredArgsConstructor
public class DataExportController {

    private final DataExportService dataExportService;

    @Operation(summary = "Export everything this rider has entered", description = "One JSON document, one "
            + "section per feature - profile, vehicles, platforms, shifts, fuel/charge entries, expenses, loans "
            + "with EMI schedules, monthly entries, document metadata. Unmasked (real registration numbers, "
            + "account numbers, licence numbers) - unlike every other endpoint's display responses, data "
            + "portability means giving the rider back exactly what they gave the system. Purely-derived data "
            + "(daily_summary, city_benchmark) isn't included since it's recomputed from what's already here.")
    @GetMapping
    public DataExportResponse export(@CurrentRider UUID riderId) {
        return dataExportService.exportForRider(riderId);
    }
}
