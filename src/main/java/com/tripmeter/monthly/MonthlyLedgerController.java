package com.tripmeter.monthly;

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

    @PostMapping("/manual")
    @ResponseStatus(HttpStatus.CREATED)
    public MonthlyEntryResponse createManual(
            @CurrentRider UUID riderId, @Valid @RequestBody CreateManualMonthlyEntryRequest request) {
        return monthlyLedgerService.createManual(riderId, request);
    }

    @GetMapping
    public List<MonthlyEntryResponse> list(@CurrentRider UUID riderId) {
        return monthlyLedgerService.list(riderId);
    }

    @GetMapping("/derived")
    public MonthlyEntryResponse derived(@CurrentRider UUID riderId, @RequestParam String yearMonth) {
        return monthlyLedgerService.getDerived(riderId, parseYearMonth(yearMonth));
    }

    @GetMapping("/growth")
    public GrowthResponse growth(@CurrentRider UUID riderId, @RequestParam String yearMonth) {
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
