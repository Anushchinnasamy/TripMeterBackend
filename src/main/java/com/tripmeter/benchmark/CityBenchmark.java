package com.tripmeter.benchmark;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "city_benchmark")
public class CityBenchmark {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Column(name = "platform_id", nullable = false)
    private UUID platformId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    /** Currently always {@code WEEKLY}; kept as free text to allow widening later. */
    @Column(name = "granularity", nullable = false, length = 10)
    private String granularity;

    @Column(name = "p25_net_per_hour", nullable = false, precision = 12, scale = 2)
    private BigDecimal p25NetPerHour;

    @Column(name = "p50_net_per_hour", nullable = false, precision = 12, scale = 2)
    private BigDecimal p50NetPerHour;

    @Column(name = "p75_net_per_hour", nullable = false, precision = 12, scale = 2)
    private BigDecimal p75NetPerHour;

    @Column(name = "rider_count", nullable = false)
    private int riderCount;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;
}
