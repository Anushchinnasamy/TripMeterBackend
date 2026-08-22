package com.tripmeter.monthly;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import com.tripmeter.earnings.EarningsDashboardService;
import com.tripmeter.earnings.dto.EarningsRollupResponse;
import com.tripmeter.monthly.dto.CreateManualMonthlyEntryRequest;
import com.tripmeter.monthly.dto.GrowthResponse;
import com.tripmeter.monthly.dto.MonthlyEntryResponse;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code monthly_entry} carries two independent sources per month
 * (unique per {@code (rider, year_month, source)}, per the Phase 1 schema):
 * {@code DERIVED} rows this service computes fresh from {@link EarningsDashboardService}'s
 * rollup, and {@code MANUAL} rows a rider enters directly - typically for a
 * month before they started using the app, when there's no shift data to
 * derive anything from. Where both exist for the same month, MANUAL wins:
 * it represents the rider's own assertion of what actually happened, and a
 * DERIVED row computed from zero shifts would otherwise silently show a
 * month of real driving as all-zero. This precedence isn't spelled out
 * verbatim anywhere - it's the natural reading of why the schema allows two
 * sources at all - so it's called out here rather than assumed silently.
 */
@Service
@RequiredArgsConstructor
public class MonthlyLedgerService {

    private final MonthlyEntryRepository monthlyEntryRepository;
    private final EarningsDashboardService earningsDashboardService;

    @Transactional
    public MonthlyEntryResponse createManual(UUID riderId, CreateManualMonthlyEntryRequest request) {
        return monthlyEntryRepository.findByRiderIdAndClientUuid(riderId, request.clientUuid())
                .map(MonthlyLedgerService::toResponse)
                .orElseGet(() -> doCreateManual(riderId, request));
    }

    private MonthlyEntryResponse doCreateManual(UUID riderId, CreateManualMonthlyEntryRequest request) {
        MonthlyEntry entry = new MonthlyEntry();
        entry.setRiderId(riderId);
        entry.setYearMonth(request.yearMonth());
        entry.setSource(MonthlyEntrySource.MANUAL);
        entry.setGrossEarnings(request.grossEarnings());
        entry.setTotalExpenses(request.totalExpenses());
        entry.setNetEarnings(request.netEarnings());
        entry.setWorkingDays(request.workingDays());
        entry.setTotalKm(request.totalKm() == null ? BigDecimal.ZERO : request.totalKm());
        entry.setTotalHours(request.totalHours() == null ? BigDecimal.ZERO : request.totalHours());
        entry.setNote(request.note());
        entry.setClientUuid(request.clientUuid());

        try {
            entry = monthlyEntryRepository.saveAndFlush(entry);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.ALREADY_EXISTS, "A manual entry already exists for this month");
        }
        return toResponse(entry);
    }

    @Transactional(readOnly = true)
    public List<MonthlyEntryResponse> list(UUID riderId) {
        return monthlyEntryRepository.findByRiderIdOrderByYearMonthDesc(riderId).stream()
                .map(MonthlyLedgerService::toResponse)
                .toList();
    }

    @Transactional
    public MonthlyEntryResponse getDerived(UUID riderId, YearMonth yearMonth) {
        return recomputeDerivedIfWorked(riderId, yearMonth)
                .map(MonthlyLedgerService::toResponse)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.NOT_FOUND, "No shifts logged for this rider in this month"));
    }

    @Transactional
    public GrowthResponse getGrowth(UUID riderId, YearMonth yearMonth) {
        Optional<MonthlyEntry> current = getEffectiveEntry(riderId, yearMonth);
        Optional<MonthlyEntry> previous = getEffectiveEntry(riderId, yearMonth.minusMonths(1));

        BigDecimal currentNet = current.map(MonthlyEntry::getNetEarnings).orElse(null);
        BigDecimal previousNet = previous.map(MonthlyEntry::getNetEarnings).orElse(null);

        GrowthCalculator.Result result = GrowthCalculator.compute(currentNet, previousNet);
        return new GrowthResponse(
                yearMonth, currentNet, previousNet, result.growthPercent(),
                result.reason() == null ? null : result.reason().name());
    }

    private Optional<MonthlyEntry> getEffectiveEntry(UUID riderId, YearMonth yearMonth) {
        Optional<MonthlyEntry> manual =
                monthlyEntryRepository.findByRiderIdAndYearMonthAndSource(riderId, yearMonth, MonthlyEntrySource.MANUAL);
        if (manual.isPresent()) {
            return manual;
        }
        return recomputeDerivedIfWorked(riderId, yearMonth);
    }

    private Optional<MonthlyEntry> recomputeDerivedIfWorked(UUID riderId, YearMonth yearMonth) {
        EarningsRollupResponse rollup =
                earningsDashboardService.getRollup(riderId, yearMonth.atDay(1), yearMonth.atEndOfMonth());
        if (rollup.daysWorked() == 0) {
            return Optional.empty();
        }

        MonthlyEntry entry = monthlyEntryRepository
                .findByRiderIdAndYearMonthAndSource(riderId, yearMonth, MonthlyEntrySource.DERIVED)
                .orElseGet(MonthlyEntry::new);
        entry.setRiderId(riderId);
        entry.setYearMonth(yearMonth);
        entry.setSource(MonthlyEntrySource.DERIVED);
        entry.setGrossEarnings(rollup.gross().add(rollup.tips()));
        entry.setTotalExpenses(rollup.variableCost().add(rollup.fixedCostAllocated()));
        entry.setNetEarnings(rollup.net());
        entry.setWorkingDays(rollup.daysWorked());
        entry.setTotalKm(rollup.distanceKm());
        entry.setTotalHours(rollup.hours());
        if (entry.getClientUuid() == null) {
            // Server-derived, not a client sync batch item - still needs a client_uuid
            // to satisfy the syncable-table uniqueness constraint (same as EmiExpenseRecorderImpl).
            entry.setClientUuid(UUID.randomUUID());
        }
        entry = monthlyEntryRepository.save(entry);
        return Optional.of(entry);
    }

    private static MonthlyEntryResponse toResponse(MonthlyEntry entry) {
        return new MonthlyEntryResponse(
                entry.getId(), entry.getYearMonth(), entry.getSource(), entry.getGrossEarnings(),
                entry.getTotalExpenses(), entry.getNetEarnings(), entry.getWorkingDays(), entry.getTotalKm(),
                entry.getTotalHours(), entry.getNote());
    }
}
