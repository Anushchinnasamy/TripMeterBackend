package com.tripmeter.vehicle;

import com.tripmeter.common.BaseEntity;
import com.tripmeter.common.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "vehicle")
public class Vehicle extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "nickname", nullable = false, length = 80)
    private String nickname;

    @Column(name = "make", nullable = false, length = 80)
    private String make;

    @Column(name = "model", nullable = false, length = 80)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private VehicleType type;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "registration_no", nullable = false)
    private String registrationNo;

    @Column(name = "registration_no_masked", nullable = false, length = 32)
    private String registrationNoMasked;

    @Column(name = "purchase_price", precision = 12, scale = 2)
    private BigDecimal purchasePrice;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "tank_capacity_l", precision = 8, scale = 3)
    private BigDecimal tankCapacityL;

    @Column(name = "battery_kwh", precision = 8, scale = 3)
    private BigDecimal batteryKwh;

    @Column(name = "current_odometer", nullable = false, precision = 10, scale = 2)
    private BigDecimal currentOdometer = BigDecimal.ZERO;

    @Column(name = "service_interval_km", precision = 10, scale = 2)
    private BigDecimal serviceIntervalKm;

    @Column(name = "last_service_odometer", precision = 10, scale = 2)
    private BigDecimal lastServiceOdometer;

    @Column(name = "last_service_date")
    private LocalDate lastServiceDate;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "is_archived", nullable = false)
    private boolean archived = false;
}
