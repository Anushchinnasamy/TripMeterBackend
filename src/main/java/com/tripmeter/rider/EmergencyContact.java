package com.tripmeter.rider;

import com.tripmeter.common.BaseEntity;
import com.tripmeter.common.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "emergency_contact")
public class EmergencyContact extends BaseEntity {

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "relation", nullable = false, length = 40)
    private String relation;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "phone_masked", nullable = false, length = 32)
    private String phoneMasked;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;
}
