package com.tripmeter.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Rider-facing day and month boundaries always resolve in Asia/Kolkata, applied
 * at query time. Storage stays UTC (Instant / TIMESTAMPTZ) - never bake the
 * offset into a stored value.
 */
public final class IndiaTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private IndiaTime() {
    }

    public static LocalDate toDate(Instant instant) {
        return instant.atZone(ZONE).toLocalDate();
    }

    public static YearMonth toYearMonth(Instant instant) {
        return YearMonth.from(instant.atZone(ZONE));
    }

    public static Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    public static Instant endOfDay(LocalDate date) {
        return date.plusDays(1).atStartOfDay(ZONE).toInstant();
    }

    public static Instant startOfMonth(YearMonth yearMonth) {
        return yearMonth.atDay(1).atStartOfDay(ZONE).toInstant();
    }

    public static Instant endOfMonth(YearMonth yearMonth) {
        return yearMonth.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant();
    }

    public static ZonedDateTime now() {
        return ZonedDateTime.now(ZONE);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static YearMonth currentYearMonth() {
        return YearMonth.now(ZONE);
    }
}
