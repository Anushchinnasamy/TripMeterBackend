package com.tripmeter.fuel;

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

/** A cached state-level petrol price observation - see V5__fuel_price.sql for why this cache exists. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "fuel_price")
public class FuelPrice {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "state", nullable = false, length = 80)
    private String state;

    @Column(name = "price_per_litre", nullable = false, precision = 8, scale = 2)
    private BigDecimal pricePerLitre;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "source", nullable = false, length = 120)
    private String source;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;
}
