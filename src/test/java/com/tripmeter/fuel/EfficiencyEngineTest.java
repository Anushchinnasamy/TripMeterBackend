package com.tripmeter.fuel;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.fuel.EfficiencyEngine.ChargePoint;
import com.tripmeter.fuel.EfficiencyEngine.EfficiencyInterval;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EfficiencyEngineTest {

    private static final Instant DAY_0 = Instant.parse("2026-01-01T08:00:00Z");

    private static ChargePoint point(int daysOffset, double odometer, double batteryKwh, double socBefore, double socAfter, double tariff) {
        return new ChargePoint(UUID.randomUUID(), DAY_0.plus(daysOffset, ChronoUnit.DAYS), BigDecimal.valueOf(odometer),
                BigDecimal.valueOf(batteryKwh), BigDecimal.valueOf(socBefore), BigDecimal.valueOf(socAfter),
                BigDecimal.valueOf(tariff), null);
    }

    @Test
    void firstEverChargeProducesNoInterval() {
        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(List.of(point(0, 1000, 3, 20, 80, 8)));
        assertThat(intervals).isEmpty();
    }

    @Test
    void computesEfficiencyAndCostFromDefaultLossFactor() {
        ChargePoint first = point(0, 1000, 3.0, 20, 80, 8.0);
        ChargePoint second = point(2, 1150, 3.0, 20, 80, 8.0); // 150 km driven, then this charge replenishes it

        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(List.of(first, second));

        assertThat(intervals).hasSize(1);
        EfficiencyInterval interval = intervals.get(0);
        // units_from_battery = 3.0 * (80-20)/100 = 1.8 kWh
        assertThat(interval.unitsFromBattery()).isEqualByComparingTo("1.8");
        assertThat(interval.distanceKm()).isEqualByComparingTo("150");
        // efficiency = 150 / 1.8 = 83.333
        assertThat(interval.efficiencyKmPerKwh()).isEqualByComparingTo(
                new BigDecimal("150").divide(new BigDecimal("1.8"), 3, java.math.RoundingMode.HALF_UP));
        // units_from_grid = 1.8 / (1 - 0.12) = 2.045454...
        BigDecimal expectedGridUnits = new BigDecimal("1.8").divide(new BigDecimal("0.88"), 6, java.math.RoundingMode.HALF_UP);
        assertThat(interval.unitsFromGrid()).isEqualByComparingTo(expectedGridUnits);
        // cost_per_km = (unitsFromGrid * tariff) / distance
        BigDecimal expectedCost = expectedGridUnits.multiply(new BigDecimal("8.0"))
                .divide(new BigDecimal("150"), 2, java.math.RoundingMode.HALF_UP);
        assertThat(interval.costPerKm()).isEqualByComparingTo(expectedCost);
    }

    @Test
    void usesMeteredGridUnitsWhenProvidedInsteadOfTheLossFactorEstimate() {
        ChargePoint first = point(0, 1000, 3.0, 20, 80, 8.0);
        ChargePoint secondWithMeter = new ChargePoint(
                UUID.randomUUID(), DAY_0.plus(2, ChronoUnit.DAYS), BigDecimal.valueOf(1150), BigDecimal.valueOf(3.0),
                BigDecimal.valueOf(20), BigDecimal.valueOf(80), BigDecimal.valueOf(8.0), BigDecimal.valueOf(2.0));

        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(List.of(first, secondWithMeter));

        assertThat(intervals).hasSize(1);
        assertThat(intervals.get(0).unitsFromGrid()).isEqualByComparingTo("2.0");
        // cost_per_km = (2.0 * 8.0) / 150
        assertThat(intervals.get(0).costPerKm()).isEqualByComparingTo(
                new BigDecimal("16.0").divide(new BigDecimal("150"), 2, java.math.RoundingMode.HALF_UP));
    }

    @Test
    void multipleChargesProduceOneIntervalEach() {
        List<ChargePoint> points = List.of(
                point(0, 1000, 3.0, 20, 90, 8.0),
                point(1, 1200, 3.0, 15, 85, 8.0),
                point(2, 1400, 3.0, 10, 80, 8.0));

        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(points);

        assertThat(intervals).hasSize(2);
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("200");
        assertThat(intervals.get(1).distanceKm()).isEqualByComparingTo("200");
    }

    @Test
    void outOfOrderTimestampsAreOrderedByOdometer() {
        ChargePoint loggedLateButFirst = new ChargePoint(
                UUID.randomUUID(), DAY_0.plus(10, ChronoUnit.DAYS), BigDecimal.valueOf(1000), BigDecimal.valueOf(3.0),
                BigDecimal.valueOf(20), BigDecimal.valueOf(80), BigDecimal.valueOf(8.0), null);
        ChargePoint loggedFirstButLater = new ChargePoint(
                UUID.randomUUID(), DAY_0, BigDecimal.valueOf(1150), BigDecimal.valueOf(3.0),
                BigDecimal.valueOf(20), BigDecimal.valueOf(80), BigDecimal.valueOf(8.0), null);

        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(List.of(loggedFirstButLater, loggedLateButFirst));

        assertThat(intervals).hasSize(1);
        // The interval is attributed to the closing (higher-odometer) entry, regardless of timestamp order.
        assertThat(intervals.get(0).chargeEntryId()).isEqualTo(loggedFirstButLater.id());
        assertThat(intervals.get(0).distanceKm()).isEqualByComparingTo("150");
    }

    @Test
    void zeroSocDeltaProducesNoInterval() {
        ChargePoint first = point(0, 1000, 3.0, 20, 80, 8.0);
        ChargePoint noOpCharge = point(2, 1150, 3.0, 50, 50, 8.0); // before == after, nothing actually charged

        List<EfficiencyInterval> intervals = EfficiencyEngine.computeIntervals(List.of(first, noOpCharge));

        assertThat(intervals).isEmpty();
    }

    @Test
    void emptyInputProducesNoIntervals() {
        assertThat(EfficiencyEngine.computeIntervals(List.of())).isEmpty();
    }
}
