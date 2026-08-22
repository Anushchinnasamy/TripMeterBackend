package com.tripmeter.fuel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * EV equivalent of {@link MileageEngine}. Each charge entry carries its own
 * before/after state of charge, so (unlike petrol) there's no "full tank"
 * flag to look for - every entry after the first is a valid interval as long
 * as distance and battery draw are both positive. Entries are ordered by
 * odometer, same reasoning as the fuel engine.
 */
public final class EfficiencyEngine {

    private static final int EFFICIENCY_SCALE = 3;
    private static final int COST_SCALE = 2;
    static final BigDecimal DEFAULT_CHARGING_LOSS_PCT = BigDecimal.valueOf(12);

    private EfficiencyEngine() {
    }

    public record ChargePoint(
            UUID id,
            Instant chargedAt,
            BigDecimal odometer,
            BigDecimal batteryKwh,
            BigDecimal socBeforePct,
            BigDecimal socAfterPct,
            BigDecimal tariffPerUnit,
            /** Actual metered grid units for this charge, if the rider logged them - skips the loss-factor estimate. */
            BigDecimal meteredUnitsFromGrid) {
    }

    public record EfficiencyInterval(
            UUID chargeEntryId, Instant chargedAt, BigDecimal distanceKm,
            BigDecimal unitsFromBattery, BigDecimal unitsFromGrid, BigDecimal efficiencyKmPerKwh, BigDecimal costPerKm) {
    }

    public enum Reason {
        INSUFFICIENT_DATA
    }

    public record RollingEfficiencyResult(BigDecimal kmPerKwh, BigDecimal costPerKm, Reason reason) {
        public static RollingEfficiencyResult of(BigDecimal kmPerKwh, BigDecimal costPerKm) {
            return new RollingEfficiencyResult(kmPerKwh, costPerKm, null);
        }

        public static RollingEfficiencyResult insufficientData() {
            return new RollingEfficiencyResult(null, null, Reason.INSUFFICIENT_DATA);
        }
    }

    public static List<EfficiencyInterval> computeIntervals(List<ChargePoint> entries) {
        return computeIntervals(entries, DEFAULT_CHARGING_LOSS_PCT);
    }

    public static List<EfficiencyInterval> computeIntervals(List<ChargePoint> entries, BigDecimal chargingLossPct) {
        List<ChargePoint> sorted = entries.stream()
                .sorted(Comparator.comparing(ChargePoint::odometer).thenComparing(ChargePoint::chargedAt))
                .toList();

        List<EfficiencyInterval> intervals = new ArrayList<>();
        ChargePoint previous = null;

        for (ChargePoint entry : sorted) {
            if (previous == null) {
                previous = entry;
                continue;
            }

            BigDecimal distance = entry.odometer().subtract(previous.odometer());
            BigDecimal unitsFromBattery = entry.batteryKwh()
                    .multiply(entry.socAfterPct().subtract(entry.socBeforePct()))
                    .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);

            if (distance.signum() > 0 && unitsFromBattery.signum() > 0) {
                BigDecimal unitsFromGrid = entry.meteredUnitsFromGrid() != null
                        ? entry.meteredUnitsFromGrid()
                        : unitsFromBattery.divide(
                                BigDecimal.ONE.subtract(chargingLossPct.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)),
                                6, RoundingMode.HALF_UP);

                BigDecimal efficiency = distance.divide(unitsFromBattery, EFFICIENCY_SCALE, RoundingMode.HALF_UP);
                BigDecimal costPerKm = unitsFromGrid.multiply(entry.tariffPerUnit()).divide(distance, COST_SCALE, RoundingMode.HALF_UP);

                intervals.add(new EfficiencyInterval(
                        entry.id(), entry.chargedAt(), distance, unitsFromBattery, unitsFromGrid, efficiency, costPerKm));
            }
            previous = entry;
        }
        return intervals;
    }

    /** Distance-weighted average of the last {@code n} intervals - same "fewer than 2 -> insufficient data" rule as mileage. */
    public static RollingEfficiencyResult rolling(List<EfficiencyInterval> intervalsOldestToNewest, int n) {
        int size = intervalsOldestToNewest.size();
        List<EfficiencyInterval> recent = size <= n ? intervalsOldestToNewest : intervalsOldestToNewest.subList(size - n, size);
        if (recent.size() < 2) {
            return RollingEfficiencyResult.insufficientData();
        }

        BigDecimal weightedEfficiencySum = BigDecimal.ZERO;
        BigDecimal weightedCostSum = BigDecimal.ZERO;
        BigDecimal totalDistance = BigDecimal.ZERO;
        for (EfficiencyInterval interval : recent) {
            weightedEfficiencySum = weightedEfficiencySum.add(interval.efficiencyKmPerKwh().multiply(interval.distanceKm()));
            weightedCostSum = weightedCostSum.add(interval.costPerKm().multiply(interval.distanceKm()));
            totalDistance = totalDistance.add(interval.distanceKm());
        }

        return RollingEfficiencyResult.of(
                weightedEfficiencySum.divide(totalDistance, EFFICIENCY_SCALE, RoundingMode.HALF_UP),
                weightedCostSum.divide(totalDistance, COST_SCALE, RoundingMode.HALF_UP));
    }
}
