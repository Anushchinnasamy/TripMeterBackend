package com.tripmeter.earnings;

import com.tripmeter.common.IndiaTime;
import com.tripmeter.common.MoneyUtil;
import com.tripmeter.earnings.dto.DailySummaryResponse;
import com.tripmeter.earnings.dto.EarningsDashboardResponse;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EarningsDashboardService {

    private final EarningsEngine earningsEngine;
    private final ShiftQueryService shiftQueryService;

    @Transactional
    public List<DailySummaryResponse> getDaily(UUID riderId, LocalDate date) {
        Set<UUID> vehicleIds = shiftQueryService
                .getShiftDaysWithVehiclesInRange(riderId, date, date)
                .getOrDefault(date, Set.of());
        return vehicleIds.stream().map(v -> earningsEngine.computeDailySummary(riderId, v, date)).toList();
    }

    @Transactional
    public EarningsRollupResponse getRollup(UUID riderId, LocalDate from, LocalDate to) {
        Map<LocalDate, Set<UUID>> daysWithVehicles = shiftQueryService.getShiftDaysWithVehiclesInRange(riderId, from, to);

        List<DailySummaryResponse> summaries = new ArrayList<>();
        for (Map.Entry<LocalDate, Set<UUID>> entry : daysWithVehicles.entrySet()) {
            for (UUID vehicleId : entry.getValue()) {
                summaries.add(earningsEngine.computeDailySummary(riderId, vehicleId, entry.getKey()));
            }
        }

        return rollUp(from, to, summaries);
    }

    @Transactional
    public EarningsDashboardResponse getDashboard(UUID riderId) {
        LocalDate today = IndiaTime.today();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate monthStart = today.withDayOfMonth(1);

        List<DailySummaryResponse> todaySummaries = getDaily(riderId, today);
        EarningsRollupResponse weekToDate = getRollup(riderId, weekStart, today);
        EarningsRollupResponse monthToDate = getRollup(riderId, monthStart, today);

        return new EarningsDashboardResponse(todaySummaries, weekToDate, monthToDate);
    }

    private static EarningsRollupResponse rollUp(LocalDate from, LocalDate to, List<DailySummaryResponse> summaries) {
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal tips = BigDecimal.ZERO;
        BigDecimal variableCost = BigDecimal.ZERO;
        BigDecimal fixedCostAllocated = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal distanceKm = BigDecimal.ZERO;
        BigDecimal hours = BigDecimal.ZERO;
        int ordersCount = 0;
        Set<LocalDate> daysWorked = new HashSet<>();

        for (DailySummaryResponse s : summaries) {
            gross = gross.add(s.gross());
            tips = tips.add(s.tips());
            variableCost = variableCost.add(s.variableCost());
            fixedCostAllocated = fixedCostAllocated.add(s.fixedCostAllocated());
            net = net.add(s.net());
            distanceKm = distanceKm.add(s.distanceKm());
            hours = hours.add(s.hours());
            ordersCount += s.ordersCount();
            daysWorked.add(s.summaryDate());
        }

        BigDecimal netPerHour = MoneyUtil.safeDivide(net, hours, MoneyUtil.MONEY_SCALE);
        BigDecimal costPerKm = MoneyUtil.safeDivide(variableCost.add(fixedCostAllocated), distanceKm, MoneyUtil.MONEY_SCALE);

        return new EarningsRollupResponse(
                from, to, gross, tips, variableCost, fixedCostAllocated, net, distanceKm, hours, ordersCount,
                netPerHour, costPerKm, daysWorked.size());
    }
}
