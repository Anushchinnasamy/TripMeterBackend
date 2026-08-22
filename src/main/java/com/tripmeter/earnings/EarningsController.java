package com.tripmeter.earnings;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.earnings.dto.DailySummaryResponse;
import com.tripmeter.earnings.dto.EarningsDashboardResponse;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Earnings", description = "The core earnings-truth dashboard - net pay, cost-per-km, cost-per-hour.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/earnings")
@RequiredArgsConstructor
public class EarningsController {

    private static final int MAX_RANGE_DAYS = 366;

    private final EarningsDashboardService earningsDashboardService;

    @Operation(summary = "Net earnings for one day, per vehicle", description = "Recomputed fresh from that day's "
            + "shifts/fuel/expenses on every call rather than trusting a possibly-stale cached row - one entry per "
            + "vehicle the rider drove that day.")
    @ApiResponse(responseCode = "200", description = "One summary per vehicle driven that day (empty if none)",
            content = @Content(examples = @ExampleObject(value = """
                    [{"vehicleId":"3fa85f64-5717-4562-b3fc-2c963f66afa6","summaryDate":"2026-08-20",\
                    "grossEarnings":1450.00,"fuelCost":210.50,"maintenanceCost":58.00,"fixedCostAllocated":95.00,\
                    "netEarnings":1086.50,"hoursOnline":7.5,"distanceKm":112.4,"netPerHour":144.87,"netPerKm":9.67}]""")))
    @GetMapping("/daily")
    public List<DailySummaryResponse> daily(
            @CurrentRider UUID riderId,
            @Parameter(description = "yyyy-MM-dd", example = "2026-08-20") @RequestParam String date) {
        return earningsDashboardService.getDaily(riderId, parseDate(date));
    }

    @Operation(summary = "Net earnings rolled up over a date range", description = "Range capped at "
            + MAX_RANGE_DAYS + " days.")
    @GetMapping("/range")
    public EarningsRollupResponse range(
            @CurrentRider UUID riderId,
            @Parameter(description = "yyyy-MM-dd, inclusive", example = "2026-08-01") @RequestParam String from,
            @Parameter(description = "yyyy-MM-dd, inclusive", example = "2026-08-20") @RequestParam String to) {
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);
        if (toDate.isBefore(fromDate)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "to must not be before from");
        }
        if (ChronoUnit.DAYS.between(fromDate, toDate) > MAX_RANGE_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Range must not exceed " + MAX_RANGE_DAYS + " days");
        }
        return earningsDashboardService.getRollup(riderId, fromDate, toDate);
    }

    @Operation(summary = "Home-screen dashboard summary", description = "Today, this week, and this month's net "
            + "earnings at a glance - the single call a frontend home screen needs.")
    @GetMapping("/dashboard")
    public EarningsDashboardResponse dashboard(@CurrentRider UUID riderId) {
        return earningsDashboardService.getDashboard(riderId);
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Date must be in yyyy-MM-dd format");
        }
    }
}
