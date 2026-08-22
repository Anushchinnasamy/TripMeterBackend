package com.tripmeter.earnings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.tripmeter.earnings.dto.DailySummaryResponse;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EarningsDashboardServiceTest {

    @Mock
    private EarningsEngine earningsEngine;

    @Mock
    private ShiftQueryService shiftQueryService;

    private EarningsDashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new EarningsDashboardService(earningsEngine, shiftQueryService);
    }

    private static DailySummaryResponse summary(
            UUID vehicleId, LocalDate date, String gross, String net, String hours, String distanceKm) {
        return new DailySummaryResponse(
                vehicleId, date, new BigDecimal(gross), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal(net), new BigDecimal(distanceKm), new BigDecimal(hours), 5, null, null);
    }

    @Test
    void rollupSumsAcrossEveryWorkedDayAndVehicleInTheRange() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleA = UUID.randomUUID();
        UUID vehicleB = UUID.randomUUID();
        LocalDate day1 = LocalDate.of(2026, 3, 1);
        LocalDate day2 = LocalDate.of(2026, 3, 2);

        when(shiftQueryService.getShiftDaysWithVehiclesInRange(riderId, day1, day2))
                .thenReturn(Map.of(day1, Set.of(vehicleA), day2, Set.of(vehicleA, vehicleB)));

        when(earningsEngine.computeDailySummary(riderId, vehicleA, day1))
                .thenReturn(summary(vehicleA, day1, "1000.00", "700.00", "8.00", "80.00"));
        when(earningsEngine.computeDailySummary(riderId, vehicleA, day2))
                .thenReturn(summary(vehicleA, day2, "500.00", "300.00", "4.00", "40.00"));
        when(earningsEngine.computeDailySummary(riderId, vehicleB, day2))
                .thenReturn(summary(vehicleB, day2, "200.00", "150.00", "2.00", "20.00"));

        EarningsRollupResponse rollup = dashboardService.getRollup(riderId, day1, day2);

        assertThat(rollup.gross()).isEqualByComparingTo("1700.00");
        assertThat(rollup.net()).isEqualByComparingTo("1150.00");
        assertThat(rollup.hours()).isEqualByComparingTo("14.00");
        assertThat(rollup.distanceKm()).isEqualByComparingTo("140.00");
        assertThat(rollup.ordersCount()).isEqualTo(15);
        assertThat(rollup.daysWorked()).isEqualTo(2);
        // netPerHour = 1150.00 / 14.00
        assertThat(rollup.netPerHour()).isEqualByComparingTo("82.14");
    }

    @Test
    void aRangeWithNoShiftsProducesAllZeroRollupNotAnError() {
        UUID riderId = UUID.randomUUID();
        LocalDate day1 = LocalDate.of(2026, 4, 1);
        LocalDate day2 = LocalDate.of(2026, 4, 5);
        when(shiftQueryService.getShiftDaysWithVehiclesInRange(riderId, day1, day2)).thenReturn(Map.of());

        EarningsRollupResponse rollup = dashboardService.getRollup(riderId, day1, day2);

        assertThat(rollup.gross()).isEqualByComparingTo("0");
        assertThat(rollup.daysWorked()).isZero();
        assertThat(rollup.netPerHour()).isNull();
        assertThat(rollup.costPerKm()).isNull();
    }
}
