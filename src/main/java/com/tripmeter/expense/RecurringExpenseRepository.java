package com.tripmeter.expense;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, UUID> {

    List<RecurringExpense> findByRiderIdAndActiveTrue(UUID riderId);

    List<RecurringExpense> findByRiderId(UUID riderId);

    /**
     * Active recurring templates whose [startDate, endDate] window overlaps the
     * given month. {@code r.endDate IS NULL} here is a column-nullness check
     * against real row data, not a bare {@code :param IS NULL} comparison, so
     * it doesn't hit the pgjdbc parameter-type-inference bug documented on
     * {@code ShiftRepository}.
     */
    @Query("SELECT r FROM RecurringExpense r WHERE r.riderId = :riderId AND r.active = true "
            + "AND r.startDate <= :monthEnd AND (r.endDate IS NULL OR r.endDate >= :monthStart)")
    List<RecurringExpense> findActiveInMonth(
            @Param("riderId") UUID riderId, @Param("monthStart") LocalDate monthStart, @Param("monthEnd") LocalDate monthEnd);
}
