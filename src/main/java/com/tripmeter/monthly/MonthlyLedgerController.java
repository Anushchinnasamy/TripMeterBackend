package com.tripmeter.monthly;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.tripmeter.auth.CurrentRider;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.monthly.dto.CreateManualMonthlyEntryRequest;
import com.tripmeter.monthly.dto.GrowthResponse;
import com.tripmeter.monthly.dto.MonthlyEntryResponse;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Monthly Ledger", description = "Month-on-month earnings summary and growth analytics.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/monthly")
@RequiredArgsConstructor
public class MonthlyLedgerController {

    private final MonthlyLedgerService monthlyLedgerService;

    @Operation(summary = "Backfill a month manually", description = "For months before the rider installed the "
            + "app - a MANUAL entry alongside any DERIVED one for the same month; DERIVED is preferred when both "
            + "exist, with a divergencePct reported so the rider can see where memory and logs disagree.")
    @PostMapping("/manual")
    @ResponseStatus(HttpStatus.CREATED)
    public MonthlyEntryResponse createManual(
            @CurrentRider UUID riderId, @Valid @RequestBody CreateManualMonthlyEntryRequest request) {
        return monthlyLedgerService.createManual(riderId, request);
    }

    @Operation(summary = "List every monthly entry (manual and derived)")
    @GetMapping
    public List<MonthlyEntryResponse> list(@CurrentRider UUID riderId) {
        return monthlyLedgerService.list(riderId);
    }

    @Operation(summary = "One month's derived summary", description = "Recomputed fresh from that month's real "
            + "shifts/fuel/expenses on every call.")
    @GetMapping("/derived")
    public MonthlyEntryResponse derived(
            @CurrentRider UUID riderId,
            @Parameter(description = "yyyy-MM", example = "2026-08") @RequestParam String yearMonth) {
        return monthlyLedgerService.getDerived(riderId, parseYearMonth(yearMonth));
    }

    @Operation(summary = "Month-on-month growth for one month", description = "NO_BASELINE if the previous month "
            + "is zero/absent, NEGATIVE_BASELINE if it's negative (a percentage swing off a loss is meaningless) - "
            + "both null with a reason, never garbage. Also includes the 3-month moving average, best/worst month, "
            + "current positive-growth streak, and gross-vs-net divergence.")
    @GetMapping("/growth")
    public GrowthResponse growth(
            @CurrentRider UUID riderId,
            @Parameter(description = "yyyy-MM", example = "2026-08") @RequestParam String yearMonth) {
        return monthlyLedgerService.getGrowth(riderId, parseYearMonth(yearMonth));
    }

    private YearMonth parseYearMonth(String value) {
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "yearMonth must be in yyyy-MM format");
        }
    }
}
