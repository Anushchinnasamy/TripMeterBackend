package com.tripmeter.ev;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.earnings.EarningsDashboardService;
import com.tripmeter.ev.dto.EvProjectionRequest;
import com.tripmeter.ev.dto.EvProjectionResponse;
import com.tripmeter.expense.MaintenanceRateCalculator;
import com.tripmeter.fuel.MileageQueryService;
import com.tripmeter.vehicle.VehicleQueryService;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Projects the breakeven point of replacing a rider's owned PETROL vehicle
 * with a candidate EV they're considering but don't own yet. The candidate's
 * running costs (efficiency, tariff, maintenance) can't come from real
 * driving history the way every other engine in this project uses - there
 * is none - so the rider supplies them directly rather than this service
 * silently reaching for {@code MaintenanceRateCalculator}'s owned-vehicle
 * default, which was calibrated for a different meaning of "we don't have
 * enough data on a vehicle you actually drive," not "you haven't bought this
 * one yet."
 */
@Service
@RequiredArgsConstructor
public class EvProjectionService {

    private static final int TRAILING_WINDOW_DAYS = 30;

    private final VehicleQueryService vehicleQueryService;
    private final MileageQueryService mileageQueryService;
    private final MaintenanceRateCalculator maintenanceRateCalculator;
    private final EarningsDashboardService earningsDashboardService;

    @Transactional(readOnly = true)
    public EvProjectionResponse project(UUID riderId, UUID currentVehicleId, EvProjectionRequest request) {
        if (!vehicleQueryService.existsForRider(currentVehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
        if (vehicleQueryService.getType(currentVehicleId) != VehicleType.PETROL) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "EV projection compares against a PETROL vehicle you currently own");
        }

        BigDecimal fuelCostPerKm = mileageQueryService.getCostPerKm(currentVehicleId);
        BigDecimal maintenanceRatePerKm = maintenanceRateCalculator.calculate(currentVehicleId).ratePerKm();
        BigDecimal currentCostPerKm = fuelCostPerKm == null ? null : MoneyUtil.money(fuelCostPerKm.add(maintenanceRatePerKm));

        // evEfficiencyKmPerKwh is @Positive at the request boundary, so this division is always defined.
        BigDecimal electricityCostPerKm =
                MoneyUtil.safeDivide(request.electricityTariffPerUnit(), request.evEfficiencyKmPerKwh(), MoneyUtil.MONEY_SCALE);
        BigDecimal projectedEvCostPerKm = MoneyUtil.money(electricityCostPerKm.add(request.evMaintenanceRatePerKm()));

        LocalDate today = IndiaTime.today();
        BigDecimal monthlyDistanceKm = earningsDashboardService
                .getRollup(riderId, today.minusDays(TRAILING_WINDOW_DAYS), today)
                .distanceKm();

        EvBreakevenCalculator.Result result =
                EvBreakevenCalculator.compute(currentCostPerKm, projectedEvCostPerKm, request.evPrice(), monthlyDistanceKm);

        return new EvProjectionResponse(
                currentVehicleId, currentCostPerKm, projectedEvCostPerKm, result.savingsPerKm(), request.evPrice(),
                monthlyDistanceKm, result.breakevenKm(), result.breakevenMonths(),
                result.reason() == null ? null : result.reason().name());
    }
}
