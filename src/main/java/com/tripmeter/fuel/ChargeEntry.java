package com.tripmeter.fuel;

import com.tripmeter.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "charge_entry")
public class ChargeEntry extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "charged_at", nullable = false)
    private Instant chargedAt;

    @Column(name = "odometer", nullable = false, precision = 10, scale = 2)
    private BigDecimal odometer;

    @Column(name = "units_kwh", nullable = false, precision = 8, scale = 3)
    private BigDecimal unitsKwh;

    @Column(name = "tariff_per_unit", nullable = false, precision = 12, scale = 2)
    private BigDecimal tariffPerUnit;

    @Column(name = "soc_before_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal socBeforePct;

    @Column(name = "soc_after_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal socAfterPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private ChargeSource source;

    @Column(name = "client_uuid", nullable = false)
    private UUID clientUuid;
}
