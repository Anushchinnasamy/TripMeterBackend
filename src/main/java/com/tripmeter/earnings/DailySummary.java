package com.tripmeter.earnings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * A pure derived read model recomputed from raw entries (shifts, fuel/charge,
 * expenses) by {@code EarningsEngine} - never user-editable. Composite PK
 * (rider_id, summary_date, vehicle_id), so no {@link com.tripmeter.common.BaseEntity}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "daily_summary")
@IdClass(DailySummaryId.class)
@EntityListeners(AuditingEntityListener.class)
public class DailySummary {

    @Id
    @Column(name = "rider_id")
    private UUID riderId;

    @Id
    @Column(name = "summary_date")
    private LocalDate summaryDate;

    @Id
    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "gross", nullable = false, precision = 12, scale = 2)
    private BigDecimal gross = BigDecimal.ZERO;

    @Column(name = "tips", nullable = false, precision = 12, scale = 2)
    private BigDecimal tips = BigDecimal.ZERO;

    @Column(name = "variable_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal variableCost = BigDecimal.ZERO;

    @Column(name = "fixed_cost_allocated", nullable = false, precision = 12, scale = 2)
    private BigDecimal fixedCostAllocated = BigDecimal.ZERO;

    @Column(name = "net", nullable = false, precision = 12, scale = 2)
    private BigDecimal net = BigDecimal.ZERO;

    @Column(name = "distance_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal distanceKm = BigDecimal.ZERO;

    @Column(name = "hours", nullable = false, precision = 8, scale = 2)
    private BigDecimal hours = BigDecimal.ZERO;

    @Column(name = "orders_count", nullable = false)
    private int ordersCount = 0;

    @Column(name = "net_per_hour", precision = 12, scale = 2)
    private BigDecimal netPerHour;

    @Column(name = "cost_per_km", precision = 12, scale = 2)
    private BigDecimal costPerKm;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;
}
