package com.tripmeter.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.expense.dto.MaintenanceRateResponse;
import com.tripmeter.shift.ShiftQueryService;
import com.tripmeter.vehicle.VehicleQueryService;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MaintenanceRateCalculatorTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private ShiftQueryService shiftQueryService;

    @Mock
    private VehicleQueryService vehicleQueryService;

    private MaintenanceRateCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new MaintenanceRateCalculator(expenseRepository, shiftQueryService, vehicleQueryService);
    }

    @Test
    void belowReliabilityFloorFallsBackToTheDefaultPetrolRateAndIsMarkedEstimated() {
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.PETROL);
        when(shiftQueryService.getTotalDistanceForVehicle(vehicleId)).thenReturn(new BigDecimal("300.00"));
        when(expenseRepository.sumAmountByVehicleIdAndCategoryIn(any(), any())).thenReturn(new BigDecimal("5000.00"));

        MaintenanceRateResponse response = calculator.calculate(vehicleId);

        assertThat(response.estimated()).isTrue();
        assertThat(response.ratePerKm()).isEqualByComparingTo("0.60");
    }

    @Test
    void belowReliabilityFloorFallsBackToTheDefaultEvRate() {
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.EV);
        when(shiftQueryService.getTotalDistanceForVehicle(vehicleId)).thenReturn(BigDecimal.ZERO);
        when(expenseRepository.sumAmountByVehicleIdAndCategoryIn(any(), any())).thenReturn(BigDecimal.ZERO);

        MaintenanceRateResponse response = calculator.calculate(vehicleId);

        assertThat(response.estimated()).isTrue();
        assertThat(response.ratePerKm()).isEqualByComparingTo("0.25");
    }

    @Test
    void aboveReliabilityFloorUsesTheRealDerivedRate() {
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.PETROL);
        when(shiftQueryService.getTotalDistanceForVehicle(vehicleId)).thenReturn(new BigDecimal("1000.00"));
        when(expenseRepository.sumAmountByVehicleIdAndCategoryIn(any(), any())).thenReturn(new BigDecimal("800.00"));

        MaintenanceRateResponse response = calculator.calculate(vehicleId);

        assertThat(response.estimated()).isFalse();
        assertThat(response.ratePerKm()).isEqualByComparingTo("0.8000");
    }

    @Test
    void aboveReliabilityFloorWithZeroMaintenanceSpendIsARealZeroRateNotAnEstimate() {
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.PETROL);
        when(shiftQueryService.getTotalDistanceForVehicle(vehicleId)).thenReturn(new BigDecimal("1000.00"));
        when(expenseRepository.sumAmountByVehicleIdAndCategoryIn(any(), any())).thenReturn(BigDecimal.ZERO);

        MaintenanceRateResponse response = calculator.calculate(vehicleId);

        assertThat(response.estimated()).isFalse();
        assertThat(response.ratePerKm()).isEqualByComparingTo("0.0000");
    }
}
