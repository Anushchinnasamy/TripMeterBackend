package com.tripmeter.benchmark;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.benchmark.dto.CityBenchmarkResponse;
import com.tripmeter.common.metrics.TripMeterMetrics;
import com.tripmeter.earnings.EarningsQueryService;
import com.tripmeter.platform.PlatformQueryService;
import com.tripmeter.rider.RiderProfileQueryService;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BenchmarkServiceTest {

    @Mock
    private CityBenchmarkRepository cityBenchmarkRepository;

    @Mock
    private RiderProfileQueryService riderProfileQueryService;

    @Mock
    private ShiftQueryService shiftQueryService;

    @Mock
    private EarningsQueryService earningsQueryService;

    @Mock
    private PlatformQueryService platformQueryService;

    @Mock
    private TripMeterMetrics metrics;

    private BenchmarkService benchmarkService;

    @BeforeEach
    void setUp() {
        benchmarkService = new BenchmarkService(
                cityBenchmarkRepository, riderProfileQueryService, shiftQueryService, earningsQueryService,
                platformQueryService, metrics);
    }

    @Test
    void riderWithNoCitySetGetsNotConfiguredNotAFabricatedBenchmark() {
        UUID riderId = UUID.randomUUID();
        UUID platformId = UUID.randomUUID();
        when(platformQueryService.isUsableByRider(platformId, riderId)).thenReturn(true);
        when(riderProfileQueryService.getCity(riderId)).thenReturn(null);

        CityBenchmarkResponse response =
                benchmarkService.getMyCityBenchmark(riderId, platformId, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 7));

        assertThat(response.reason()).isEqualTo("NOT_CONFIGURED");
        assertThat(response.p50NetPerHour()).isNull();
    }

    @Test
    void fewerThanFiveContributingRidersIsInsufficientCohort() {
        UUID riderId = UUID.randomUUID();
        UUID platformId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 7);
        when(platformQueryService.isUsableByRider(platformId, riderId)).thenReturn(true);
        when(riderProfileQueryService.getCity(riderId)).thenReturn("Chennai");

        List<UUID> cohort = List.of(riderId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        when(riderProfileQueryService.getRiderIdsInCity("Chennai")).thenReturn(cohort);
        for (UUID r : cohort) {
            when(shiftQueryService.getShiftDatesForPlatformInRange(r, platformId, start, end))
                    .thenReturn(Set.of(start));
            when(earningsQueryService.sumNetAndHoursOnDates(r, start, end, Set.of(start)))
                    .thenReturn(new EarningsQueryService.RiderPeriodTotals(new BigDecimal("500.00"), new BigDecimal("5.00")));
        }

        CityBenchmarkResponse response = benchmarkService.getMyCityBenchmark(riderId, platformId, start, end);

        assertThat(response.reason()).isEqualTo("INSUFFICIENT_COHORT");
        assertThat(response.riderCount()).isEqualTo(4);
        assertThat(response.p50NetPerHour()).isNull();
    }

    @Test
    void fiveOrMoreContributingRidersProducesRealPercentilesAndPersists() {
        UUID riderId = UUID.randomUUID();
        UUID platformId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 7);
        when(platformQueryService.isUsableByRider(platformId, riderId)).thenReturn(true);
        when(riderProfileQueryService.getCity(riderId)).thenReturn("Chennai");

        String[] netPerHourValues = {"100.00", "150.00", "200.00", "250.00", "300.00"};
        List<UUID> cohort = List.of(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        when(riderProfileQueryService.getRiderIdsInCity("Chennai")).thenReturn(cohort);
        for (int i = 0; i < cohort.size(); i++) {
            UUID r = cohort.get(i);
            when(shiftQueryService.getShiftDatesForPlatformInRange(r, platformId, start, end)).thenReturn(Set.of(start));
            BigDecimal net = new BigDecimal(netPerHourValues[i]).multiply(BigDecimal.TEN);
            when(earningsQueryService.sumNetAndHoursOnDates(r, start, end, Set.of(start)))
                    .thenReturn(new EarningsQueryService.RiderPeriodTotals(net, BigDecimal.TEN));
        }
        when(cityBenchmarkRepository.findByCityAndPlatformIdAndPeriodStartAndPeriodEndAndGranularity(
                "Chennai", platformId, start, end, "WEEKLY")).thenReturn(Optional.empty());
        when(cityBenchmarkRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CityBenchmarkResponse response = benchmarkService.getMyCityBenchmark(riderId, platformId, start, end);

        assertThat(response.reason()).isNull();
        assertThat(response.riderCount()).isEqualTo(5);
        assertThat(response.p50NetPerHour()).isEqualByComparingTo("200.00");
        assertThat(response.p25NetPerHour()).isEqualByComparingTo("150.00");
        assertThat(response.p75NetPerHour()).isEqualByComparingTo("250.00");
    }
}
