package com.tripmeter.earnings;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.earnings.dto.DailySummaryResponse;
import com.tripmeter.expense.FixedCostAllocator;
import com.tripmeter.expense.MaintenanceRateCalculator;
import com.tripmeter.expense.dto.FixedCostAllocationResponse;
import com.tripmeter.fuel.MileageQueryService;
import com.tripmeter.shift.ShiftDayAggregate;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recomputes and persists one {@code daily_summary} row from raw shift, fuel/
 * charge and expense data - the "pure derived read model" Phase 1's schema
 * comment on {@link DailySummary} named this class for. Recomputed fresh on
 * every call (cheap at this data scale) rather than relying on the
 * {@code SUMMARY_RECOMPUTE_REQUESTED} outbox events Phase 7 writes on every
 * shift change; draining that queue on a schedule is Phase 13's job (the same
 * "build the logic now, wire the scheduler later" split Phase 5 used for
 * document-expiry reminders). The persisted row still exists so a future
 * scheduled drain has something to upsert into, and so this data survives
 * being read without a full recompute once that job exists.
 *
 * <p><b>Net earnings formula, decided and documented (CLAUDE.md names "net
 * earnings" as a formula this project must implement exactly, but the copy
 * available here doesn't spell out its terms):</b> {@code net = gross + tips -
 * variableCost - fixedCostAllocated}, where {@code variableCost = distanceKm *
 * (fuelCostPerKm + maintenanceRatePerKm)} - the two per-km rates this project
 * already computes in Phases 8 and 9 - and {@code fixedCostAllocated} is that
 * month's {@link FixedCostAllocator} per-day figure, charged only on days the
 * rider actually worked (this method is only ever invoked for a day with at
 * least one shift). This is the natural convergence point of every engine
 * built so far, and is the one place in this codebase where a formula is
 * inferred rather than quoted - flagged here per this project's own rule to
 * say so rather than guess silently.
 */
@Service
@RequiredArgsConstructor
public class EarningsEngine implements EarningsQueryService {

    private final ShiftQueryService shiftQueryService;
    private final MileageQueryService mileageQueryService;
    private final FixedCostAllocator fixedCostAllocator;
    private final MaintenanceRateCalculator maintenanceRateCalculator;
    private final DailySummaryRepository dailySummaryRepository;

    @Transactional
    public DailySummaryResponse computeDailySummary(UUID riderId, UUID vehicleId, LocalDate date) {
        ShiftDayAggregate aggregate = shiftQueryService.getDayAggregate(riderId, vehicleId, date);
        if (aggregate.shiftCount() == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "No shifts logged for this vehicle on this date");
        }

        BigDecimal fuelCostPerKm = mileageQueryService.getCostPerKm(vehicleId);
        BigDecimal maintenanceRatePerKm = maintenanceRateCalculator.calculate(vehicleId).ratePerKm();
        BigDecimal costPerKmDriven = (fuelCostPerKm == null ? BigDecimal.ZERO : fuelCostPerKm).add(maintenanceRatePerKm);
        BigDecimal variableCost = MoneyUtil.money(aggregate.distanceKm().multiply(costPerKmDriven));

        FixedCostAllocationResponse allocation = fixedCostAllocator.allocateForMonth(riderId, YearMonth.from(date));
        BigDecimal fixedCostAllocated = allocation.perDayAllocation();

        BigDecimal gross = MoneyUtil.money(aggregate.gross());
        BigDecimal tips = MoneyUtil.money(aggregate.tips());
        BigDecimal net = MoneyUtil.money(gross.add(tips).subtract(variableCost).subtract(fixedCostAllocated));
        BigDecimal hours = MoneyUtil.scale(aggregate.hours(), 2);
        BigDecimal distanceKm = MoneyUtil.distance(aggregate.distanceKm());
        BigDecimal netPerHour = MoneyUtil.safeDivide(net, hours, MoneyUtil.MONEY_SCALE);
        BigDecimal costPerKm = MoneyUtil.safeDivide(variableCost.add(fixedCostAllocated), distanceKm, MoneyUtil.MONEY_SCALE);

        DailySummaryId id = new DailySummaryId(riderId, date, vehicleId);
        DailySummary summary = dailySummaryRepository.findById(id).orElseGet(DailySummary::new);
        summary.setRiderId(riderId);
        summary.setSummaryDate(date);
        summary.setVehicleId(vehicleId);
        summary.setGross(gross);
        summary.setTips(tips);
        summary.setVariableCost(variableCost);
        summary.setFixedCostAllocated(fixedCostAllocated);
        summary.setNet(net);
        summary.setDistanceKm(distanceKm);
        summary.setHours(hours);
        summary.setOrdersCount(aggregate.ordersCount());
        summary.setNetPerHour(netPerHour);
        summary.setCostPerKm(costPerKm);
        summary.setComputedAt(Instant.now());
        dailySummaryRepository.save(summary);

        return toResponse(summary);
    }

    @Override
    @Transactional
    public RiderPeriodTotals sumNetAndHoursOnDates(
            UUID riderId, LocalDate rangeFrom, LocalDate rangeTo, Set<LocalDate> qualifyingDates) {
        // A qualifying date's daily_summary row may not exist yet (nothing has
        // ever asked for it) or may be stale - recompute it fresh for every
        // vehicle the rider drove that date before summing, same "recompute on
        // read" contract as computeDailySummary itself.
        Map<LocalDate, Set<UUID>> daysWithVehicles =
                shiftQueryService.getShiftDaysWithVehiclesInRange(riderId, rangeFrom, rangeTo);
        for (LocalDate date : qualifyingDates) {
            for (UUID vehicleId : daysWithVehicles.getOrDefault(date, Set.of())) {
                computeDailySummary(riderId, vehicleId, date);
            }
        }

        BigDecimal net = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.ZERO;
        for (DailySummary row : dailySummaryRepository.findByRiderIdAndSummaryDateBetween(riderId, rangeFrom, rangeTo)) {
            if (qualifyingDates.contains(row.getSummaryDate())) {
                net = net.add(row.getNet());
                hours = hours.add(row.getHours());
            }
        }
        return new RiderPeriodTotals(net, hours);
    }

    private static DailySummaryResponse toResponse(DailySummary s) {
        return new DailySummaryResponse(
                s.getVehicleId(), s.getSummaryDate(), s.getGross(), s.getTips(), s.getVariableCost(),
                s.getFixedCostAllocated(), s.getNet(), s.getDistanceKm(), s.getHours(), s.getOrdersCount(),
                s.getNetPerHour(), s.getCostPerKm());
    }
}
