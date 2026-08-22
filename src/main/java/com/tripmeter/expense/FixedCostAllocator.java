package com.tripmeter.expense;

import com.tripmeter.common.MoneyUtil;
import com.tripmeter.expense.dto.FixedCostAllocationResponse;
import com.tripmeter.loan.LoanQueryService;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code allocateForMonth}: sum(active recurring monthly-equivalent amounts +
 * active loan EMIs) / working days in the month, per CLAUDE.md's fixed-cost
 * formula.
 *
 * <p><b>Ambiguity flagged, decided explicitly:</b> CLAUDE.md's wording ("sum of
 * active recurring monthly amounts") doesn't say how a {@code WEEKLY} template
 * should count toward a monthly total. This converts it to a monthly-equivalent
 * via {@code amount * 52 / 12} (a year's worth of weekly payments spread evenly
 * across 12 months) rather than either dropping it or counting the raw weekly
 * figure as if it were monthly - the latter would understate a weekly cost by
 * roughly 4.3x. Documented in PROGRESS.md as an interpretation of an
 * underspecified point, not a silent guess.
 */
@Service
@RequiredArgsConstructor
public class FixedCostAllocator {

    private static final BigDecimal WEEKS_PER_YEAR = BigDecimal.valueOf(52);
    private static final BigDecimal MONTHS_PER_YEAR = BigDecimal.valueOf(12);

    private final RecurringExpenseRepository recurringExpenseRepository;
    private final LoanQueryService loanQueryService;
    private final ShiftQueryService shiftQueryService;

    @Transactional(readOnly = true)
    public FixedCostAllocationResponse allocateForMonth(UUID riderId, YearMonth yearMonth) {
        List<RecurringExpense> active = recurringExpenseRepository.findActiveInMonth(
                riderId, yearMonth.atDay(1), yearMonth.atEndOfMonth());

        BigDecimal recurringTotal = active.stream()
                .map(FixedCostAllocator::monthlyEquivalent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal emiTotal = loanQueryService.getTotalActiveEmiAmount(riderId);
        BigDecimal totalFixedCosts = MoneyUtil.money(recurringTotal.add(emiTotal));

        int workingDays = shiftQueryService.getDistinctShiftDatesInMonth(riderId, yearMonth).size();
        int divisor = Math.max(workingDays, 1);
        BigDecimal perDayAllocation = MoneyUtil.safeDivide(totalFixedCosts, BigDecimal.valueOf(divisor), MoneyUtil.MONEY_SCALE);

        return new FixedCostAllocationResponse(yearMonth, totalFixedCosts, workingDays, perDayAllocation);
    }

    private static BigDecimal monthlyEquivalent(RecurringExpense expense) {
        return switch (expense.getPeriod()) {
            case MONTHLY -> expense.getAmount();
            case WEEKLY -> expense.getAmount().multiply(WEEKS_PER_YEAR).divide(MONTHS_PER_YEAR, 10, java.math.RoundingMode.HALF_UP);
        };
    }
}
