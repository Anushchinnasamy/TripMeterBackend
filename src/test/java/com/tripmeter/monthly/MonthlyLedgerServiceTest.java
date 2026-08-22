package com.tripmeter.monthly;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.earnings.EarningsDashboardService;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import com.tripmeter.monthly.dto.GrowthResponse;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MonthlyLedgerServiceTest {

    @Mock
    private MonthlyEntryRepository monthlyEntryRepository;

    @Mock
    private EarningsDashboardService earningsDashboardService;

    private MonthlyLedgerService ledgerService;

    @BeforeEach
    void setUp() {
        ledgerService = new MonthlyLedgerService(monthlyEntryRepository, earningsDashboardService);
    }

    private static EarningsRollupResponse rollup(YearMonth ym, String net, int daysWorked) {
        return new EarningsRollupResponse(
                ym.atDay(1), ym.atEndOfMonth(), new BigDecimal("1000"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, new BigDecimal(net), BigDecimal.ZERO, BigDecimal.ZERO, 0, null, null, daysWorked);
    }

    @Test
    void manualEntryTakesPrecedenceOverDerivedForTheSameMonth() {
        UUID riderId = UUID.randomUUID();
        YearMonth ym = YearMonth.of(2026, 3);
        YearMonth prevYm = ym.minusMonths(1);

        MonthlyEntry manual = new MonthlyEntry();
        manual.setNetEarnings(new BigDecimal("5000.00"));
        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, ym, MonthlyEntrySource.MANUAL))
                .thenReturn(Optional.of(manual));
        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, prevYm, MonthlyEntrySource.MANUAL))
                .thenReturn(Optional.empty());
        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, prevYm, MonthlyEntrySource.DERIVED))
                .thenReturn(Optional.empty());
        when(earningsDashboardService.getRollup(riderId, prevYm.atDay(1), prevYm.atEndOfMonth()))
                .thenReturn(rollup(prevYm, "4000.00", 20));
        when(monthlyEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GrowthResponse growth = ledgerService.getGrowth(riderId, ym);

        // Manual (5000.00) is used for the current month, not a recomputed derived value
        assertThat(growth.currentNetEarnings()).isEqualByComparingTo("5000.00");
        assertThat(growth.previousNetEarnings()).isEqualByComparingTo("4000.00");
        assertThat(growth.reason()).isNull();
        // (5000-4000)/4000 * 100 = 25.00
        assertThat(growth.growthPercent()).isEqualByComparingTo("25.00");
    }

    @Test
    void aPreviousMonthWithNoShiftsAndNoManualEntryHasNoBaseline() {
        UUID riderId = UUID.randomUUID();
        YearMonth ym = YearMonth.of(2026, 4);
        YearMonth prevYm = ym.minusMonths(1);

        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, ym, MonthlyEntrySource.MANUAL))
                .thenReturn(Optional.empty());
        when(earningsDashboardService.getRollup(riderId, ym.atDay(1), ym.atEndOfMonth()))
                .thenReturn(rollup(ym, "1500.00", 5));
        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, ym, MonthlyEntrySource.DERIVED))
                .thenReturn(Optional.empty());
        when(monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, prevYm, MonthlyEntrySource.MANUAL))
                .thenReturn(Optional.empty());
        // Zero working days -> no data at all that month, not even a persisted zero row
        when(earningsDashboardService.getRollup(riderId, prevYm.atDay(1), prevYm.atEndOfMonth()))
                .thenReturn(rollup(prevYm, "0", 0));
        when(monthlyEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GrowthResponse growth = ledgerService.getGrowth(riderId, ym);

        assertThat(growth.currentNetEarnings()).isEqualByComparingTo("1500.00");
        assertThat(growth.previousNetEarnings()).isNull();
        assertThat(growth.reason()).isEqualTo("NO_BASELINE");
    }
}
