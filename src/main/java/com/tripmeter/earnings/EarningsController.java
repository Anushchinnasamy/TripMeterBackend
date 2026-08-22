package com.tripmeter.earnings;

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

@RestController
@RequestMapping("/api/v1/earnings")
@RequiredArgsConstructor
public class EarningsController {

    private static final int MAX_RANGE_DAYS = 366;

    private final EarningsDashboardService earningsDashboardService;

    @GetMapping("/daily")
    public List<DailySummaryResponse> daily(@CurrentRider UUID riderId, @RequestParam String date) {
        return earningsDashboardService.getDaily(riderId, parseDate(date));
    }

    @GetMapping("/range")
    public EarningsRollupResponse range(
            @CurrentRider UUID riderId, @RequestParam String from, @RequestParam String to) {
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
