package com.tripmeter.fuel;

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
@Table(name = "fuel_entry")
public class FuelEntry extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "filled_at", nullable = false)
    private Instant filledAt;

    @Column(name = "odometer", nullable = false, precision = 10, scale = 2)
    private BigDecimal odometer;

    @Column(name = "litres", nullable = false, precision = 8, scale = 3)
    private BigDecimal litres;

    @Column(name = "price_per_litre", nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerLitre;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "is_tank_full", nullable = false)
    private boolean tankFull;

    @Column(name = "station_name", length = 120)
    private String stationName;

    @Column(name = "client_uuid", nullable = false)
    private UUID clientUuid;
}
