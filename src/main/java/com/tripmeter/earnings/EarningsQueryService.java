package com.tripmeter.earnings;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * The narrow read surface {@code benchmark} needs from {@code earnings} -
 * a rider's already-computed net earnings and hours summed across a
 * specific set of qualifying dates, without importing {@link DailySummary}
 * directly. Same cross-feature pattern as {@code shift.ShiftQueryService}.
 */
public interface EarningsQueryService {

    record RiderPeriodTotals(BigDecimal net, BigDecimal hours) {
    }

    /**
     * Sums {@code net}/{@code hours} across every persisted {@code daily_summary}
     * row (any vehicle) this rider has in {@code [rangeFrom, rangeTo]} whose
     * date is also in {@code qualifyingDates}.
     */
    RiderPeriodTotals sumNetAndHoursOnDates(UUID riderId, LocalDate rangeFrom, LocalDate rangeTo, Set<LocalDate> qualifyingDates);
}
