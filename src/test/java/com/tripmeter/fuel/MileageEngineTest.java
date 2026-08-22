package com.tripmeter.fuel;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.fuel.MileageEngine.FuelPoint;
import com.tripmeter.fuel.MileageEngine.MileageInterval;
import com.tripmeter.fuel.MileageEngine.RollingMileageResult;
import com.tripmeter.fuel.MileageEngine.Trend;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MileageEngineTest {

    private static final Instant DAY_0 = Instant.parse("2026-01-01T08:00:00Z");

    private static FuelPoint point(int daysOffset, double odometer, double litres, boolean tankFull) {
        return new FuelPoint(UUID.randomUUID(), DAY_0.plus(daysOffset, ChronoUnit.DAYS), BigDecimal.valueOf(odometer),
                BigDecimal.valueOf(litres), tankFull);
    }

    // ---- computeIntervals ----

    @Test
    void firstEverEntryProducesNoInterval() {
        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(point(0, 1000, 8, true)));
        assertThat(intervals).isEmpty();
    }

    @Test
    void exactlyTwoFullFillsProduceExactlyOneInterval() {
        FuelPoint first = point(0, 1000, 8, true);
        FuelPoint second = point(10, 1400, 30, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(first, second));

        assertThat(intervals).hasSize(1);
        MileageInterval interval = intervals.get(0);
        assertThat(interval.distanceKm()).isEqualByComparingTo("400");
        assertThat(interval.litres()).isEqualByComparingTo("30");
        assertThat(interval.kmPerLitre()).isEqualByComparingTo(new BigDecimal("400").divide(new BigDecimal("30"), 3, java.math.RoundingMode.HALF_UP));
    }

    @Test
    void singleIntervalIsComputedCorrectly() {
        // Same as the two-entry case, phrased as CLAUDE.md's "single interval" scenario.
        FuelPoint f1 = point(0, 5000, 10, true);
        FuelPoint f2 = point(3, 5300, 25, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(f1, f2));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("300");
        assertThat(intervals.get(0).litres()).isEqualByComparingTo("25");
    }

    @Test
    void aPartialFillBetweenTwoFullFillsAddsItsLitresWithoutEndingTheInterval() {
        FuelPoint full1 = point(0, 1000, 8, true);
        FuelPoint partial = point(3, 1150, 5, false);
        FuelPoint full2 = point(6, 1400, 10, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(full1, partial, full2));

        assertThat(intervals).hasSize(1);
        MileageInterval interval = intervals.get(0);
        assertThat(interval.distanceKm()).isEqualByComparingTo("400"); // 1400 - 1000, spans the whole interval
        assertThat(interval.litres()).isEqualByComparingTo("15"); // 5 (partial) + 10 (closing full fill)
    }

    @Test
    void multiplePartialFillsBetweenTwoFullFillsAllAccumulate() {
        FuelPoint full1 = point(0, 1000, 8, true);
        FuelPoint partialA = point(2, 1100, 3, false);
        FuelPoint partialB = point(4, 1200, 2, false);
        FuelPoint full2 = point(6, 1400, 9, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(full1, partialA, partialB, full2));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).litres()).isEqualByComparingTo("14"); // 3 + 2 + 9
    }

    @Test
    void aPartialFillLoggedBeforeTheFirstFullTankIsIgnored() {
        FuelPoint partialBeforeBaseline = point(0, 900, 4, false);
        FuelPoint full1 = point(1, 1000, 8, true);
        FuelPoint full2 = point(5, 1300, 20, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(partialBeforeBaseline, full1, full2));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("300");
        assertThat(intervals.get(0).litres()).isEqualByComparingTo("20"); // the ignored partial's 4L is NOT included
    }

    @Test
    void outOfOrderTimestampsDoNotCorruptTheSequence_orderedByOdometerInstead() {
        // Entry B is logged (and timestamped) as if it happened first, but its
        // odometer reading is actually the later one - a backdated correction.
        FuelPoint entryLoggedLateButActuallyFirst = new FuelPoint(
                UUID.randomUUID(), DAY_0.plus(10, ChronoUnit.DAYS), BigDecimal.valueOf(1000), BigDecimal.valueOf(8), true);
        FuelPoint entryLoggedFirstButActuallyLater = new FuelPoint(
                UUID.randomUUID(), DAY_0, BigDecimal.valueOf(1400), BigDecimal.valueOf(20), true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(
                List.of(entryLoggedFirstButActuallyLater, entryLoggedLateButActuallyFirst));

        assertThat(intervals).hasSize(1);
        // The interval must run from the lower odometer to the higher one, regardless of timestamp order.
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("400");
        assertThat(intervals.get(0).fromEntryId()).isEqualTo(entryLoggedLateButActuallyFirst.id());
        assertThat(intervals.get(0).toEntryId()).isEqualTo(entryLoggedFirstButActuallyLater.id());
    }

    @Test
    void aFill400KmAfterTheLastOneIsJustARegularLongInterval() {
        FuelPoint full1 = point(0, 1000, 8, true);
        FuelPoint full2 = point(20, 1400, 32, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(full1, full2));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("400");
        assertThat(intervals.get(0).kmPerLitre()).isEqualByComparingTo("12.500");
    }

    @Test
    void twoFillUpsOnTheSameDayBothCount() {
        Instant sameDayMorning = DAY_0;
        Instant sameDayEvening = DAY_0.plus(8, ChronoUnit.HOURS);
        FuelPoint full1 = new FuelPoint(UUID.randomUUID(), sameDayMorning, BigDecimal.valueOf(1000), BigDecimal.valueOf(8), true);
        FuelPoint full2 = new FuelPoint(UUID.randomUUID(), sameDayEvening, BigDecimal.valueOf(1120), BigDecimal.valueOf(9), true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(full1, full2));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("120");
    }

    @Test
    void anOdometerResetStillProducesAWellDefinedSequenceByOrdering() {
        // A vehicle's odometer was replaced/reset - readings after the reset are
        // smaller numbers than before. The engine has no way to know this happened
        // and simply orders by odometer value, which is the documented, correct
        // behavior here: write-time validation (ShiftService/VehicleQueryService
        // pattern) is what rejects a regressed odometer before it ever reaches
        // this pure computation - this test documents that boundary.
        FuelPoint beforeReset = point(0, 45000, 8, true);
        FuelPoint afterReset = point(5, 200, 10, true); // smaller odometer value than beforeReset

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(beforeReset, afterReset));

        assertThat(intervals).hasSize(1);
        // Ordered by odometer ascending: afterReset (200) comes before beforeReset (45000).
        assertThat(intervals.get(0).fromEntryId()).isEqualTo(afterReset.id());
        assertThat(intervals.get(0).toEntryId()).isEqualTo(beforeReset.id());
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("44800");
    }

    @Test
    void emptyInputProducesNoIntervals() {
        assertThat(MileageEngine.computeIntervals(List.of())).isEmpty();
    }

    @Test
    void onlyPartialFillsNeverProduceAnInterval() {
        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(
                point(0, 1000, 4, false), point(2, 1050, 3, false), point(4, 1100, 5, false)));
        assertThat(intervals).isEmpty();
    }

    // ---- rollingMileage ----

    @Test
    void rollingMileageIsNullWithInsufficientDataReasonForFewerThanTwoIntervals() {
        List<MileageInterval> zero = MileageEngine.computeIntervals(List.of(point(0, 1000, 8, true)));
        RollingMileageResult resultZero = MileageEngine.rollingMileage(zero, 5);
        assertThat(resultZero.kmPerLitre()).isNull();
        assertThat(resultZero.reason()).isEqualTo(MileageEngine.Reason.INSUFFICIENT_DATA);

        List<MileageInterval> one = MileageEngine.computeIntervals(List.of(point(0, 1000, 8, true), point(5, 1300, 20, true)));
        RollingMileageResult resultOne = MileageEngine.rollingMileage(one, 5);
        assertThat(resultOne.kmPerLitre()).isNull();
        assertThat(resultOne.reason()).isEqualTo(MileageEngine.Reason.INSUFFICIENT_DATA);
    }

    @Test
    void rollingMileageIsDistanceWeightedNotCountWeighted() {
        // Interval A: 1000 km on 100 L -> 10 km/L (huge distance)
        // Interval B: 10 km on 1 L -> 10 km/L (tiny distance) - same ratio, shouldn't move the needle either way
        // Interval C: 100 km on 20 L -> 5 km/L (drags the average down, weighted by its own distance)
        FuelPoint p0 = point(0, 0, 8, true);
        FuelPoint p1 = point(1, 1000, 100, true);
        FuelPoint p2 = point(2, 1010, 1, true);
        FuelPoint p3 = point(3, 1110, 20, true);

        List<MileageInterval> intervals = MileageEngine.computeIntervals(List.of(p0, p1, p2, p3));
        assertThat(intervals).hasSize(3);

        RollingMileageResult result = MileageEngine.rollingMileage(intervals, 5);
        // total distance = 1000+10+100=1110, total-weighted-sum = 10*1000 + 10*10 + 5*100 = 10000+100+500=10600
        // 10600/1110 = 9.55045...
        assertThat(result.kmPerLitre()).isEqualByComparingTo(new BigDecimal("10600").divide(new BigDecimal("1110"), 3, java.math.RoundingMode.HALF_UP));
    }

    @Test
    void rollingMileageOnlyUsesTheLastNIntervals() {
        List<FuelPoint> points = new java.util.ArrayList<>();
        points.add(point(0, 0, 8, true));
        // 6 more full fills, each 100 km apart, litres varying so each interval has a distinct ratio.
        double odo = 0;
        double[] litresPerLeg = {10, 10, 10, 10, 10, 5}; // last leg is a clear outlier (100/5=20 km/l)
        for (int i = 0; i < litresPerLeg.length; i++) {
            odo += 100;
            points.add(point(i + 1, odo, litresPerLeg[i], true));
        }
        List<MileageInterval> intervals = MileageEngine.computeIntervals(points);
        assertThat(intervals).hasSize(6);

        RollingMileageResult last3 = MileageEngine.rollingMileage(intervals, 3);
        // Last 3 intervals: litres 10,10,5 over 100km each -> weighted avg = (10+10+20)/3... using formula:
        // weightedSum = 10*100 + 10*100 + 20*100 = 4000, totalDistance=300 -> 13.333
        assertThat(last3.kmPerLitre()).isEqualByComparingTo(new BigDecimal("4000").divide(new BigDecimal("300"), 3, java.math.RoundingMode.HALF_UP));
    }

    // ---- trend ----

    @Test
    void trendIsInsufficientDataWithFewerThanSixIntervals() {
        List<FuelPoint> points = List.of(point(0, 0, 8, true), point(1, 100, 10, true), point(2, 200, 10, true));
        List<MileageInterval> intervals = MileageEngine.computeIntervals(points);
        assertThat(MileageEngine.trend(intervals)).isEqualTo(Trend.INSUFFICIENT_DATA);
    }

    @Test
    void trendDetectsImprovingMileage() {
        // First 3 intervals: 100km/10L = 10 km/l each. Last 3: 100km/5L = 20 km/l each (big improvement).
        List<FuelPoint> points = new java.util.ArrayList<>();
        points.add(point(0, 0, 8, true));
        double[] litres = {10, 10, 10, 5, 5, 5};
        double odo = 0;
        for (int i = 0; i < litres.length; i++) {
            odo += 100;
            points.add(point(i + 1, odo, litres[i], true));
        }
        List<MileageInterval> intervals = MileageEngine.computeIntervals(points);
        assertThat(intervals).hasSize(6);
        assertThat(MileageEngine.trend(intervals)).isEqualTo(Trend.IMPROVING);
    }

    @Test
    void trendDetectsDegradingMileage() {
        List<FuelPoint> points = new java.util.ArrayList<>();
        points.add(point(0, 0, 8, true));
        double[] litres = {5, 5, 5, 10, 10, 10};
        double odo = 0;
        for (int i = 0; i < litres.length; i++) {
            odo += 100;
            points.add(point(i + 1, odo, litres[i], true));
        }
        List<MileageInterval> intervals = MileageEngine.computeIntervals(points);
        assertThat(MileageEngine.trend(intervals)).isEqualTo(Trend.DEGRADING);
    }

    @Test
    void trendIsStableWhenChangeIsWithinNoiseBand() {
        List<FuelPoint> points = new java.util.ArrayList<>();
        points.add(point(0, 0, 8, true));
        // 10.0 km/l vs 10.05 km/l - well within the +/-2% stability band.
        double[] litres = {10, 10, 10, 9.95, 9.95, 9.95};
        double odo = 0;
        for (int i = 0; i < litres.length; i++) {
            odo += 100;
            points.add(point(i + 1, odo, litres[i], true));
        }
        List<MileageInterval> intervals = MileageEngine.computeIntervals(points);
        assertThat(MileageEngine.trend(intervals)).isEqualTo(Trend.STABLE);
    }
}
