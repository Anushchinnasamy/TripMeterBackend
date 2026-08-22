package com.tripmeter.benchmark;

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

@RestController
@RequestMapping("/api/v1/benchmarks")
@RequiredArgsConstructor
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    @GetMapping("/city")
    public CityBenchmarkResponse myCityBenchmark(
            @CurrentRider UUID riderId,
            @RequestParam UUID platformId,
            @RequestParam(required = false) String periodStart,
            @RequestParam(required = false) String periodEnd) {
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
