package com.tripmeter.fuel;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.common.metrics.TripMeterMetrics;
import com.tripmeter.fuel.dto.MileageIntervalResponse;
import com.tripmeter.fuel.dto.MileageResponse;
import com.tripmeter.vehicle.VehicleQueryService;
import com.tripmeter.vehicle.VehicleType;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VehicleMileageService implements MileageQueryService {

    private static final int ROLLING_WINDOW = 5;

    private final FuelEntryRepository fuelEntryRepository;
    private final ChargeEntryRepository chargeEntryRepository;
    private final VehicleQueryService vehicleQueryService;
    private final TripMeterMetrics metrics;

    @Transactional(readOnly = true)
    public MileageResponse getMileage(UUID riderId, UUID vehicleId) {
        if (!vehicleQueryService.existsForRider(vehicleId, riderId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Vehicle not found");
        }
        VehicleType type = vehicleQueryService.getType(vehicleId);
        return type == VehicleType.PETROL ? petrolMileage(vehicleId) : evEfficiency(vehicleId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getCostPerKm(UUID vehicleId) {
        VehicleType type = vehicleQueryService.getType(vehicleId);
        MileageResponse mileage = type == VehicleType.PETROL ? petrolMileage(vehicleId) : evEfficiency(vehicleId);
        return mileage.costPerKm();
    }

    private MileageResponse petrolMileage(UUID vehicleId) {
        List<FuelEntry> entries = fuelEntryRepository.findByVehicleIdOrderByFilledAtAsc(vehicleId);
        List<MileageEngine.FuelPoint> points = entries.stream()
                .map(e -> new MileageEngine.FuelPoint(e.getId(), e.getFilledAt(), e.getOdometer(), e.getLitres(), e.isTankFull()))
                .toList();

        List<MileageEngine.MileageInterval> intervals = MileageEngine.computeIntervals(points);
        MileageEngine.RollingMileageResult rolling = MileageEngine.rollingMileage(intervals, ROLLING_WINDOW);
        MileageEngine.Trend trend = MileageEngine.trend(intervals);

        var latestPrice = entries.stream()
                .max(Comparator.comparing(FuelEntry::getFilledAt))
                .map(FuelEntry::getPricePerLitre);

        BigDecimal costPerKm = null;
        String costPerKmReason = "INSUFFICIENT_DATA";
        if (rolling.kmPerLitre() != null && latestPrice.isPresent()) {
            costPerKm = MoneyUtil.safeDivide(latestPrice.get(), rolling.kmPerLitre(), 2);
            costPerKmReason = null;
        } else {
            metrics.incrementMileageComputationFailure();
        }

        List<MileageIntervalResponse> intervalResponses = intervals.stream()
                .map(i -> new MileageIntervalResponse(i.fromFilledAt(), i.toFilledAt(), i.distanceKm(), i.litres(), i.kmPerLitre()))
                .toList();

        return new MileageResponse(
                vehicleId, VehicleType.PETROL, "KM_PER_LITRE",
                rolling.kmPerLitre(), rolling.reason() == null ? null : rolling.reason().name(),
                costPerKm, costPerKmReason,
                trend.name(), intervalResponses);
    }

    private MileageResponse evEfficiency(UUID vehicleId) {
        BigDecimal batteryKwh = vehicleQueryService.getBatteryKwh(vehicleId);
        List<ChargeEntry> entries = chargeEntryRepository.findByVehicleIdOrderByChargedAtAsc(vehicleId);
        List<EfficiencyEngine.ChargePoint> points = entries.stream()
                // units_kwh is the rider's metered grid units for that charge (mandatory on
                // every entry), not the vehicle's total capacity - passed as meteredUnitsFromGrid
                // so the engine uses it directly and skips the charging-loss estimate.
                .map(e -> new EfficiencyEngine.ChargePoint(
                        e.getId(), e.getChargedAt(), e.getOdometer(), batteryKwh, e.getSocBeforePct(),
                        e.getSocAfterPct(), e.getTariffPerUnit(), e.getUnitsKwh()))
                .toList();

        List<EfficiencyEngine.EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(points);
        EfficiencyEngine.RollingEfficiencyResult rolling = EfficiencyEngine.rolling(intervals, ROLLING_WINDOW);
        String trend = "NOT_APPLICABLE";
        if (rolling.reason() != null) {
            metrics.incrementMileageComputationFailure();
        }

        List<MileageIntervalResponse> intervalResponses = intervals.stream()
                .map(i -> new MileageIntervalResponse(i.chargedAt(), i.chargedAt(), i.distanceKm(), i.unitsFromBattery(), i.efficiencyKmPerKwh()))
                .toList();

        return new MileageResponse(
                vehicleId, VehicleType.EV, "KM_PER_KWH",
                rolling.kmPerKwh(), rolling.reason() == null ? null : rolling.reason().name(),
                rolling.costPerKm(), rolling.reason() == null ? null : rolling.reason().name(),
                trend, intervalResponses);
    }
}
