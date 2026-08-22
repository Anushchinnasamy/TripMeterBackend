package com.tripmeter.ev;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.common.BusinessException;
import com.tripmeter.earnings.EarningsDashboardService;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import com.tripmeter.ev.dto.EvProjectionRequest;
import com.tripmeter.ev.dto.EvProjectionResponse;
import com.tripmeter.expense.MaintenanceRateCalculator;
import com.tripmeter.expense.dto.MaintenanceRateResponse;
import com.tripmeter.fuel.MileageQueryService;
import com.tripmeter.vehicle.VehicleQueryService;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EvProjectionServiceTest {

    @Mock
    private VehicleQueryService vehicleQueryService;

    @Mock
    private MileageQueryService mileageQueryService;

    @Mock
    private MaintenanceRateCalculator maintenanceRateCalculator;

    @Mock
    private EarningsDashboardService earningsDashboardService;

    private EvProjectionService service;

    @BeforeEach
    void setUp() {
        service = new EvProjectionService(vehicleQueryService, mileageQueryService, maintenanceRateCalculator, earningsDashboardService);
    }

    private static EarningsRollupResponse rollup(String distanceKm) {
        return new EarningsRollupResponse(
                LocalDate.now().minusDays(30), LocalDate.now(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal(distanceKm), BigDecimal.ZERO, 0, null, null, 10);
    }

    @Test
    void nonOwnedVehicleIsRejected() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.existsForRider(vehicleId, riderId)).thenReturn(false);

        EvProjectionRequest request = new EvProjectionRequest(
                new BigDecimal("150000"), new BigDecimal("50"), new BigDecimal("8"), new BigDecimal("0.25"));

        assertThatThrownBy(() -> service.project(riderId, vehicleId, request)).isInstanceOf(BusinessException.class);
    }

    @Test
    void anEvCurrentVehicleIsRejectedSinceProjectionCompareAgainstAnOwnedPetrolVehicle() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.existsForRider(vehicleId, riderId)).thenReturn(true);
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.EV);

        EvProjectionRequest request = new EvProjectionRequest(
                new BigDecimal("150000"), new BigDecimal("50"), new BigDecimal("8"), new BigDecimal("0.25"));

        assertThatThrownBy(() -> service.project(riderId, vehicleId, request)).isInstanceOf(BusinessException.class);
    }

    @Test
    void computesARealProjectionFromCurrentVehicleCostsAndTrailingDistance() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.existsForRider(vehicleId, riderId)).thenReturn(true);
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.PETROL);
        when(mileageQueryService.getCostPerKm(vehicleId)).thenReturn(new BigDecimal("2.50"));
        when(maintenanceRateCalculator.calculate(vehicleId))
                .thenReturn(new MaintenanceRateResponse(vehicleId, new BigDecimal("0.50"), true, BigDecimal.ZERO, BigDecimal.ZERO));
        when(earningsDashboardService.getRollup(any(), any(), any())).thenReturn(rollup("1500.00"));

        // electricity cost/km = 8 / 50 = 0.16; + evMaintenance 0.25 = 0.41 projected EV cost/km
        // current cost/km = 2.50 + 0.50 = 3.00; savings = 2.59/km
        EvProjectionRequest request = new EvProjectionRequest(
                new BigDecimal("150000"), new BigDecimal("50"), new BigDecimal("8"), new BigDecimal("0.25"));

        EvProjectionResponse response = service.project(riderId, vehicleId, request);

        assertThat(response.currentCostPerKm()).isEqualByComparingTo("3.00");
        assertThat(response.projectedEvCostPerKm()).isEqualByComparingTo("0.41");
        assertThat(response.savingsPerKm()).isEqualByComparingTo("2.59");
        assertThat(response.reason()).isNull();
        assertThat(response.breakevenKm()).isNotNull();
        assertThat(response.breakevenMonths()).isNotNull();
    }

    @Test
    void noFuelHistoryOnCurrentVehicleIsInsufficientData() {
        UUID riderId = UUID.randomUUID();
        UUID vehicleId = UUID.randomUUID();
        when(vehicleQueryService.existsForRider(vehicleId, riderId)).thenReturn(true);
        when(vehicleQueryService.getType(vehicleId)).thenReturn(VehicleType.PETROL);
        when(mileageQueryService.getCostPerKm(vehicleId)).thenReturn(null);
        when(maintenanceRateCalculator.calculate(vehicleId))
                .thenReturn(new MaintenanceRateResponse(vehicleId, new BigDecimal("0.50"), true, BigDecimal.ZERO, BigDecimal.ZERO));
        when(earningsDashboardService.getRollup(any(), any(), any())).thenReturn(rollup("1500.00"));

        EvProjectionRequest request = new EvProjectionRequest(
                new BigDecimal("150000"), new BigDecimal("50"), new BigDecimal("8"), new BigDecimal("0.25"));

        EvProjectionResponse response = service.project(riderId, vehicleId, request);

        assertThat(response.currentCostPerKm()).isNull();
        assertThat(response.reason()).isEqualTo("INSUFFICIENT_DATA");
    }
}
