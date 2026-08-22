package com.tripmeter.fuel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Tank-to-tank mileage. Only a pair of consecutive <em>full-tank</em>
 * fill-ups yields a valid interval; a partial fill between them adds its
 * litres to the denominator without ending the interval. Entries are
 * ordered by odometer (not by {@code filledAt}) so a backdated or
 * out-of-order timestamp never corrupts the sequence - the odometer is
 * ground truth for "what actually happened in what order."
 */
public final class MileageEngine {

    private static final int MILEAGE_SCALE = 3;

    private MileageEngine() {
    }

    public record FuelPoint(UUID id, Instant filledAt, BigDecimal odometer, BigDecimal litres, boolean tankFull) {
    }

    public record MileageInterval(
            UUID fromEntryId, UUID toEntryId, Instant fromFilledAt, Instant toFilledAt,
            BigDecimal distanceKm, BigDecimal litres, BigDecimal kmPerLitre) {
    }

    public enum Reason {
        INSUFFICIENT_DATA
    }

    public record RollingMileageResult(BigDecimal kmPerLitre, Reason reason) {
        public static RollingMileageResult of(BigDecimal value) {
            return new RollingMileageResult(value, null);
        }

        public static RollingMileageResult insufficientData() {
            return new RollingMileageResult(null, Reason.INSUFFICIENT_DATA);
        }
    }

    public enum Trend {
        IMPROVING, STABLE, DEGRADING, INSUFFICIENT_DATA
    }

    /**
     * Walks entries in odometer order. Ignores the first full-tank entry (no
     * prior baseline), and any partial fill logged before the first full tank
     * (nothing to attach it to yet). Every partial fill between two full
     * tanks folds its litres into the following interval's denominator.
     */
    public static List<MileageInterval> computeIntervals(List<FuelPoint> entries) {
        List<FuelPoint> sorted = entries.stream()
                .sorted(Comparator.comparing(FuelPoint::odometer).thenComparing(FuelPoint::filledAt))
                .toList();

        List<MileageInterval> intervals = new ArrayList<>();
        FuelPoint anchor = null;
        BigDecimal pendingLitres = BigDecimal.ZERO;

        for (FuelPoint entry : sorted) {
            if (!entry.tankFull()) {
                if (anchor != null) {
                    pendingLitres = pendingLitres.add(entry.litres());
                }
                continue;
            }

            if (anchor == null) {
                anchor = entry;
                pendingLitres = BigDecimal.ZERO;
                continue;
            }

            BigDecimal distance = entry.odometer().subtract(anchor.odometer());
            BigDecimal totalLitres = pendingLitres.add(entry.litres());
            if (totalLitres.signum() > 0) {
                BigDecimal kmPerLitre = distance.divide(totalLitres, MILEAGE_SCALE, RoundingMode.HALF_UP);
                intervals.add(new MileageInterval(
                        anchor.id(), entry.id(), anchor.filledAt(), entry.filledAt(), distance, totalLitres, kmPerLitre));
            }
            anchor = entry;
            pendingLitres = BigDecimal.ZERO;
        }
        return intervals;
    }

    /**
     * Distance-weighted average of the last {@code n} intervals' km/l values
     * - a 500 km interval counts for more than a 20 km one, unlike a plain
     * average over interval count.
     */
    public static RollingMileageResult rollingMileage(List<MileageInterval> intervalsOldestToNewest, int n) {
        List<MileageInterval> recent = lastN(intervalsOldestToNewest, n);
        if (recent.size() < 2) {
            return RollingMileageResult.insufficientData();
        }
        return RollingMileageResult.of(distanceWeightedAverage(recent));
    }

    /**
     * Compares the distance-weighted average of the last 3 intervals against
     * the 3 before those - needs a full group of 3 on both sides, not a
     * partial one, or the comparison isn't the one this method promises.
     */
    public static Trend trend(List<MileageInterval> intervalsOldestToNewest) {
        List<MileageInterval> last3 = lastN(intervalsOldestToNewest, 3);
        List<MileageInterval> previous3 = lastN(
                intervalsOldestToNewest.subList(0, Math.max(0, intervalsOldestToNewest.size() - last3.size())), 3);

        if (last3.size() < 3 || previous3.size() < 3) {
            return Trend.INSUFFICIENT_DATA;
        }

        BigDecimal recentAvg = distanceWeightedAverage(last3);
        BigDecimal previousAvg = distanceWeightedAverage(previous3);
        if (previousAvg.signum() == 0) {
            return Trend.INSUFFICIENT_DATA;
        }

        // A +/-2% band absorbs measurement noise (a rider's odometer/pump-litre rounding)
        // rather than flip-flopping the trend on a negligible difference.
        BigDecimal percentChange = recentAvg.subtract(previousAvg)
                .divide(previousAvg, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
        if (percentChange.compareTo(BigDecimal.valueOf(2)) > 0) {
            return Trend.IMPROVING;
        }
        if (percentChange.compareTo(BigDecimal.valueOf(-2)) < 0) {
            return Trend.DEGRADING;
        }
        return Trend.STABLE;
    }

    private static List<MileageInterval> lastN(List<MileageInterval> oldestToNewest, int n) {
        int size = oldestToNewest.size();
        return size <= n ? oldestToNewest : oldestToNewest.subList(size - n, size);
    }

    private static BigDecimal distanceWeightedAverage(List<MileageInterval> intervals) {
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalDistance = BigDecimal.ZERO;
        for (MileageInterval interval : intervals) {
            weightedSum = weightedSum.add(interval.kmPerLitre().multiply(interval.distanceKm()));
            totalDistance = totalDistance.add(interval.distanceKm());
        }
        return weightedSum.divide(totalDistance, MILEAGE_SCALE, RoundingMode.HALF_UP);
    }
}
