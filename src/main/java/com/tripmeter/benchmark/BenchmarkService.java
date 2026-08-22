package com.tripmeter.benchmark;

import com.tripmeter.benchmark.dto.CityBenchmarkResponse;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.common.metrics.TripMeterMetrics;
import com.tripmeter.earnings.EarningsQueryService;
import com.tripmeter.platform.PlatformQueryService;
import com.tripmeter.rider.RiderProfileQueryService;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes (and upserts into {@code city_benchmark}) a k-anonymized
 * distribution of net-earnings-per-hour among riders who share a city and
 * drove for a given platform in a given period. A rider's own contribution
 * is their {@code daily_summary} net/hours totals - already fully cost-accounted
 * by {@code EarningsEngine} - summed across just the calendar dates they had
 * an active shift on *that* platform; a day they also drove another platform
 * still counts (whole-day net isn't split per platform, since nothing in this
 * project tracks costs at that granularity), a documented simplification
 * rather than an invented platform-level cost allocation.
 */
@Service
@RequiredArgsConstructor
public class BenchmarkService {

    private static final String GRANULARITY_WEEKLY = "WEEKLY";

    private final CityBenchmarkRepository cityBenchmarkRepository;
    private final RiderProfileQueryService riderProfileQueryService;
    private final ShiftQueryService shiftQueryService;
    private final EarningsQueryService earningsQueryService;
    private final PlatformQueryService platformQueryService;
    private final TripMeterMetrics metrics;

    @Transactional
    public CityBenchmarkResponse getMyCityBenchmark(UUID riderId, UUID platformId, LocalDate periodStart, LocalDate periodEnd) {
        if (!platformQueryService.isUsableByRider(platformId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Platform not found");
        }

        String city = riderProfileQueryService.getCity(riderId);
        if (city == null || city.isBlank()) {
            return new CityBenchmarkResponse(
                    null, platformId, periodStart, periodEnd, GRANULARITY_WEEKLY, null, null, null, 0, "NOT_CONFIGURED");
        }

        return computeBenchmark(city, platformId, periodStart, periodEnd);
    }

    private CityBenchmarkResponse computeBenchmark(String city, UUID platformId, LocalDate periodStart, LocalDate periodEnd) {
        List<BigDecimal> netPerHourByRider = new ArrayList<>();
        for (UUID candidateRiderId : riderProfileQueryService.getRiderIdsInCity(city)) {
            Set<LocalDate> qualifyingDates =
                    shiftQueryService.getShiftDatesForPlatformInRange(candidateRiderId, platformId, periodStart, periodEnd);
            if (qualifyingDates.isEmpty()) {
                continue;
            }

            EarningsQueryService.RiderPeriodTotals totals =
                    earningsQueryService.sumNetAndHoursOnDates(candidateRiderId, periodStart, periodEnd, qualifyingDates);
            BigDecimal netPerHour = MoneyUtil.safeDivide(totals.net(), totals.hours(), MoneyUtil.MONEY_SCALE);
            if (netPerHour != null) {
                netPerHourByRider.add(netPerHour);
            }
        }

        int riderCount = netPerHourByRider.size();
        if (!BenchmarkCalculator.meetsKAnonymity(riderCount)) {
            metrics.incrementBenchmarkCohortRejection();
            return new CityBenchmarkResponse(
                    city, platformId, periodStart, periodEnd, GRANULARITY_WEEKLY, null, null, null, riderCount, "INSUFFICIENT_COHORT");
        }

        netPerHourByRider.sort(Comparator.naturalOrder());
        BigDecimal p25 = BenchmarkCalculator.percentile(netPerHourByRider, 25);
        BigDecimal p50 = BenchmarkCalculator.percentile(netPerHourByRider, 50);
        BigDecimal p75 = BenchmarkCalculator.percentile(netPerHourByRider, 75);

        CityBenchmark benchmark = cityBenchmarkRepository
                .findByCityAndPlatformIdAndPeriodStartAndPeriodEndAndGranularity(city, platformId, periodStart, periodEnd, GRANULARITY_WEEKLY)
                .orElseGet(CityBenchmark::new);
        benchmark.setCity(city);
        benchmark.setPlatformId(platformId);
        benchmark.setPeriodStart(periodStart);
        benchmark.setPeriodEnd(periodEnd);
        benchmark.setGranularity(GRANULARITY_WEEKLY);
        benchmark.setP25NetPerHour(p25);
        benchmark.setP50NetPerHour(p50);
        benchmark.setP75NetPerHour(p75);
        benchmark.setRiderCount(riderCount);
        benchmark.setComputedAt(Instant.now());
        cityBenchmarkRepository.save(benchmark);

        return new CityBenchmarkResponse(city, platformId, periodStart, periodEnd, GRANULARITY_WEEKLY, p25, p50, p75, riderCount, null);
    }
}
