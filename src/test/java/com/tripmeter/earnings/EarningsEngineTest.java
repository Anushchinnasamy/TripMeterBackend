package com.tripmeter.earnings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.common.BusinessException;
import com.tripmeter.earnings.dto.DailySummaryResponse;
import com.tripmeter.expense.FixedCostAllocator;
import com.tripmeter.expense.MaintenanceRateCalculator;
import com.tripmeter.expense.dto.FixedCostAllocationResponse;
import com.tripmeter.expense.dto.MaintenanceRateResponse;
import com.tripmeter.fuel.MileageQueryService;
import com.tripmeter.shift.ShiftDayAggregate;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EarningsEngineTest {

    @Mock
    private ShiftQueryService shiftQueryService;

    @Mock
    private MileageQueryService mileageQueryService;

    @Mock
    private FixedCostAllocator fixedCostAllocator;

    @Mock
    private MaintenanceRateCalculator maintenanceRateCalculator;

    @Mock
    private DailySummaryRepository dailySummaryRepository;

    private EarningsEngine engine;

    @BeforeEach
    void setUp() {
        engine = new EarningsEngine(
                shiftQueryService, mileageQueryService, fixedCostAllocator, maintenanceRateCalculator, dailySummaryRepository);
    }

    @Test
    void computesNetAsGrossPlusTipsMinusVariableAndFixedCosts() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 3, 10);

        when(shiftQueryService.getDayAggregate(riderId, vehicleId, date))
                .thenReturn(new ShiftDayAggregate(
                        new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("100.00"),
                        new BigDecimal("8.00"), 20, 3));
        when(mileageQueryService.getCostPerKm(vehicleId)).thenReturn(new BigDecimal("2.00"));
        when(maintenanceRateCalculator.calculate(vehicleId))
                .thenReturn(new MaintenanceRateResponse(vehicleId, new BigDecimal("0.60"), true, BigDecimal.ZERO, BigDecimal.ZERO));
        when(fixedCostAllocator.allocateForMonth(riderId, YearMonth.from(date)))
                .thenReturn(new FixedCostAllocationResponse(YearMonth.from(date), new BigDecimal("500.00"), 10, new BigDecimal("50.00")));
        when(dailySummaryRepository.findById(any())).thenReturn(Optional.empty());

        DailySummaryResponse response = engine.computeDailySummary(riderId, vehicleId, date);

        // variableCost = 100 * (2.00 + 0.60) = 260.00
        assertThat(response.variableCost()).isEqualByComparingTo("260.00");
        assertThat(response.fixedCostAllocated()).isEqualByComparingTo("50.00");
        // net = 1000 + 100 - 260 - 50 = 790.00
        assertThat(response.net()).isEqualByComparingTo("790.00");
        assertThat(response.netPerHour()).isEqualByComparingTo("98.75");
        assertThat(response.ordersCount()).isEqualTo(20);
    }

    @Test
    void missingFuelCostPerKmIsTreatedAsZeroNotAnError() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 3, 10);

        when(shiftQueryService.getDayAggregate(riderId, vehicleId, date))
                .thenReturn(new ShiftDayAggregate(
                        new BigDecimal("500.00"), BigDecimal.ZERO, new BigDecimal("50.00"),
                        new BigDecimal("4.00"), 5, 1));
        when(mileageQueryService.getCostPerKm(vehicleId)).thenReturn(null);
        when(maintenanceRateCalculator.calculate(vehicleId))
                .thenReturn(new MaintenanceRateResponse(vehicleId, new BigDecimal("0.25"), true, BigDecimal.ZERO, BigDecimal.ZERO));
        when(fixedCostAllocator.allocateForMonth(riderId, YearMonth.from(date)))
                .thenReturn(new FixedCostAllocationResponse(YearMonth.from(date), BigDecimal.ZERO, 1, BigDecimal.ZERO));
        when(dailySummaryRepository.findById(any())).thenReturn(Optional.empty());

        DailySummaryResponse response = engine.computeDailySummary(riderId, vehicleId, date);

        // variableCost = 50 * (0 + 0.25) = 12.50
        assertThat(response.variableCost()).isEqualByComparingTo("12.50");
        assertThat(response.net()).isEqualByComparingTo("487.50");
    }

    @Test
    void aDateWithNoShiftsIsRejectedRatherThanProducingAFabricatedZeroRow() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 3, 10);

        when(shiftQueryService.getDayAggregate(riderId, vehicleId, date)).thenReturn(ShiftDayAggregate.empty());

        assertThatThrownBy(() -> engine.computeDailySummary(riderId, vehicleId, date))
                .isInstanceOf(BusinessException.class);
    }
}
