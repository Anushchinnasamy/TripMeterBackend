package com.tripmeter.monthly;

import com.tripmeter.common.BaseEntity;
import com.tripmeter.common.YearMonthDateConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "monthly_entry")
public class MonthlyEntry extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Convert(converter = YearMonthDateConverter.class)
    @Column(name = "year_month", nullable = false)
    private YearMonth yearMonth;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private MonthlyEntrySource source;

    @Column(name = "gross_earnings", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossEarnings;

    @Column(name = "total_expenses", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalExpenses;

    @Column(name = "net_earnings", nullable = false, precision = 12, scale = 2)
    private BigDecimal netEarnings;

    @Column(name = "working_days", nullable = false)
    private int workingDays;

    @Column(name = "total_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalKm = BigDecimal.ZERO;

    @Column(name = "total_hours", nullable = false, precision = 8, scale = 2)
    private BigDecimal totalHours = BigDecimal.ZERO;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "client_uuid", nullable = false)
    private UUID clientUuid;
}
