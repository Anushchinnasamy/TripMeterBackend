package com.tripmeter.shift;

import com.tripmeter.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "shift")
public class Shift extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "platform_id", nullable = false)
    private UUID platformId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at", nullable = false)
    private Instant endedAt;

    @Column(name = "gross_earnings", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossEarnings;

    @Column(name = "tips", nullable = false, precision = 12, scale = 2)
    private BigDecimal tips = BigDecimal.ZERO;

    @Column(name = "orders_count", nullable = false)
    private int ordersCount = 0;

    @Column(name = "start_odometer", nullable = false, precision = 10, scale = 2)
    private BigDecimal startOdometer;

    @Column(name = "end_odometer", nullable = false, precision = 10, scale = 2)
    private BigDecimal endOdometer;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "client_uuid", nullable = false)
    private UUID clientUuid;

    @Column(name = "superseded_by")
    private UUID supersededBy;

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
