package com.tripmeter.expense;

import com.tripmeter.common.MoneyUtil;
import com.tripmeter.expense.dto.MaintenanceRateResponse;
import com.tripmeter.shift.ShiftQueryService;
import com.tripmeter.vehicle.VehicleQueryService;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Per-km maintenance rate for a vehicle: total maintenance-class spend divided
 * by total distance driven on it. Below the reliability floor of 500 km
 * driven, the real rate is too noisy to trust, so this falls back to a
 * documented default and marks the result {@code estimated}.
 */
@Service
@RequiredArgsConstructor
public class MaintenanceRateCalculator {

    private static final Set<ExpenseCategory> MAINTENANCE_CATEGORIES =
            EnumSet.of(ExpenseCategory.MAINTENANCE, ExpenseCategory.TYRE, ExpenseCategory.SERVICE);

    private static final BigDecimal MIN_RELIABLE_DISTANCE_KM = BigDecimal.valueOf(500);
    private static final BigDecimal DEFAULT_RATE_PETROL = new BigDecimal("0.60");
    private static final BigDecimal DEFAULT_RATE_EV = new BigDecimal("0.25");

    private final ExpenseRepository expenseRepository;
    private final ShiftQueryService shiftQueryService;
    private final VehicleQueryService vehicleQueryService;

    @Transactional(readOnly = true)
    public MaintenanceRateResponse calculate(UUID vehicleId) {
        VehicleType type = vehicleQueryService.getType(vehicleId);
        BigDecimal totalDistance = shiftQueryService.getTotalDistanceForVehicle(vehicleId);
        BigDecimal totalMaintenanceCost = expenseRepository.sumAmountByVehicleIdAndCategoryIn(
                vehicleId, List.copyOf(MAINTENANCE_CATEGORIES));

        if (totalDistance.compareTo(MIN_RELIABLE_DISTANCE_KM) < 0) {
            BigDecimal defaultRate = type == VehicleType.PETROL ? DEFAULT_RATE_PETROL : DEFAULT_RATE_EV;
            return new MaintenanceRateResponse(vehicleId, defaultRate, true, totalDistance, totalMaintenanceCost);
        }

        BigDecimal rate = MoneyUtil.safeDivide(totalMaintenanceCost, totalDistance, 4);
        return new MaintenanceRateResponse(vehicleId, rate, false, totalDistance, totalMaintenanceCost);
    }
}
