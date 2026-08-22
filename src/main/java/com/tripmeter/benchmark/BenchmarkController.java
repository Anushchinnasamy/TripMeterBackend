package com.tripmeter.benchmark;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.benchmark.dto.CityBenchmarkResponse;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.IndiaTime;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Benchmarks", description = "City/platform earnings percentiles, k-anonymized across at least 5 riders.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/benchmarks")
@RequiredArgsConstructor
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    @Operation(summary = "This rider's percentile position in their city/platform cohort", description =
            "Uses the rider's own profile city and defaults to the current Monday-Sunday week when no period is "
            + "given. Returns 200 with reason=INSUFFICIENT_COHORT (never partial percentiles) when fewer than 5 "
            + "riders qualify - no query can narrow a cohort down to identify one individual.")
    @ApiResponse(responseCode = "200", description = "Either a full cohort (percentiles populated, reason null) "
            + "or an under-5 cohort (percentiles null, reason INSUFFICIENT_COHORT, riderCount still reported)",
            content = @Content(examples = {
                    @ExampleObject(name = "Cohort met", value = """
                            {"city":"Chennai","platformId":"3fa85f64-5717-4562-b3fc-2c963f66afa6","periodStart":"2026-08-17",\
                            "periodEnd":"2026-08-23","granularity":"WEEKLY","p25":95.20,"p50":128.40,"p75":162.75,\
                            "riderCount":14,"reason":null}"""),
                    @ExampleObject(name = "Cohort too small", value = """
                            {"city":"Chennai","platformId":"3fa85f64-5717-4562-b3fc-2c963f66afa6","periodStart":"2026-08-17",\
                            "periodEnd":"2026-08-23","granularity":"WEEKLY","p25":null,"p50":null,"p75":null,\
                            "riderCount":3,"reason":"INSUFFICIENT_COHORT"}""")}))
    @GetMapping("/city")
    public CityBenchmarkResponse myCityBenchmark(
            @CurrentRider UUID riderId,
            @RequestParam UUID platformId,
            @Parameter(description = "yyyy-MM-dd, defaults to this week's Monday") @RequestParam(required = false) String periodStart,
            @Parameter(description = "yyyy-MM-dd, defaults to this week's Sunday") @RequestParam(required = false) String periodEnd) {
        LocalDate today = IndiaTime.today();
        LocalDate defaultStart = today.with(DayOfWeek.MONDAY);
        LocalDate defaultEnd = defaultStart.plusDays(6);

        LocalDate start = periodStart == null ? defaultStart : parseDate(periodStart);
        LocalDate end = periodEnd == null ? defaultEnd : parseDate(periodEnd);
        if (end.isBefore(start)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "periodEnd must not be before periodStart");
        }

        return benchmarkService.getMyCityBenchmark(riderId, platformId, start, end);
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Date must be in yyyy-MM-dd format");
        }
    }
}
