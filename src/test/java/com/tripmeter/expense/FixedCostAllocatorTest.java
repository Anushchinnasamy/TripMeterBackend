package com.tripmeter.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.tripmeter.expense.dto.FixedCostAllocationResponse;
import com.tripmeter.loan.LoanQueryService;
import com.tripmeter.shift.ShiftQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FixedCostAllocatorTest {

    @Mock
    private RecurringExpenseRepository recurringExpenseRepository;

    @Mock
    private LoanQueryService loanQueryService;

    @Mock
    private ShiftQueryService shiftQueryService;

    private FixedCostAllocator allocator;

    @BeforeEach
    void setUp() {
        allocator = new FixedCostAllocator(recurringExpenseRepository, loanQueryService, shiftQueryService);
    }

    private RecurringExpense recurring(BigDecimal amount, RecurringPeriod period) {
        RecurringExpense expense = new RecurringExpense();
        expense.setAmount(amount);
        expense.setPeriod(period);
        return expense;
    }

    @Test
    void addingAShiftToAMonthVisiblyChangesThatMonthsPerDayAllocation() {
        UUID riderId = UUID.randomUUID();
        YearMonth month = YearMonth.of(2026, 3);
        when(recurringExpenseRepository.findActiveInMonth(eq(riderId), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(recurring(new BigDecimal("3000.00"), RecurringPeriod.MONTHLY)));
        when(loanQueryService.getTotalActiveEmiAmount(riderId)).thenReturn(new BigDecimal("2000.00"));

        // 10 working days -> 500.00/day
        when(shiftQueryService.getDistinctShiftDatesInMonth(riderId, month))
                .thenReturn(Set.of(
                        LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3),
                        LocalDate.of(2026, 3, 4), LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 6),
                        LocalDate.of(2026, 3, 7), LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 9),
                        LocalDate.of(2026, 3, 10)));
        FixedCostAllocationResponse before = allocator.allocateForMonth(riderId, month);
        assertThat(before.workingDays()).isEqualTo(10);
        assertThat(before.totalFixedCosts()).isEqualByComparingTo("5000.00");
        assertThat(before.perDayAllocation()).isEqualByComparingTo("500.00");

        // Add an 11th working day (a new shift logged that month) -> divisor changes, allocation drops
        when(shiftQueryService.getDistinctShiftDatesInMonth(riderId, month))
                .thenReturn(Set.of(
                        LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 3),
                        LocalDate.of(2026, 3, 4), LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 6),
                        LocalDate.of(2026, 3, 7), LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 9),
                        LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11)));
        FixedCostAllocationResponse after = allocator.allocateForMonth(riderId, month);

        assertThat(after.workingDays()).isEqualTo(11);
        assertThat(after.totalFixedCosts()).isEqualByComparingTo(before.totalFixedCosts());
        assertThat(after.perDayAllocation()).isNotEqualByComparingTo(before.perDayAllocation());
        assertThat(after.perDayAllocation()).isEqualByComparingTo("454.55");
    }

    @Test
    void zeroWorkingDaysDoesNotDivideByZero() {
        UUID riderId = UUID.randomUUID();
        YearMonth month = YearMonth.of(2026, 4);
        when(recurringExpenseRepository.findActiveInMonth(eq(riderId), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
        when(loanQueryService.getTotalActiveEmiAmount(riderId)).thenReturn(new BigDecimal("1200.00"));
        when(shiftQueryService.getDistinctShiftDatesInMonth(riderId, month)).thenReturn(Set.of());

        FixedCostAllocationResponse response = allocator.allocateForMonth(riderId, month);

        assertThat(response.workingDays()).isZero();
        assertThat(response.perDayAllocation()).isEqualByComparingTo("1200.00");
    }

    @Test
    void weeklyRecurringExpenseIsConvertedToItsMonthlyEquivalent() {
        UUID riderId = UUID.randomUUID();
        YearMonth month = YearMonth.of(2026, 5);
        when(recurringExpenseRepository.findActiveInMonth(eq(riderId), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(recurring(new BigDecimal("100.00"), RecurringPeriod.WEEKLY)));
        when(loanQueryService.getTotalActiveEmiAmount(riderId)).thenReturn(BigDecimal.ZERO);
        when(shiftQueryService.getDistinctShiftDatesInMonth(riderId, month)).thenReturn(Set.of(LocalDate.of(2026, 5, 1)));

        FixedCostAllocationResponse response = allocator.allocateForMonth(riderId, month);

        // 100 * 52 / 12 = 433.33...
        assertThat(response.totalFixedCosts()).isEqualByComparingTo("433.33");
    }
}
