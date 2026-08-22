package com.tripmeter.rider;

import com.tripmeter.common.crypto.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Shares its primary key with {@link Rider} (rider_id is both PK and FK), so
 * it does not extend {@link com.tripmeter.common.BaseEntity} - there is no
 * separate surrogate id to generate. Because the id is assigned by the
 * caller (never DB- or Hibernate-generated), Spring Data can't tell "new"
 * from "existing" by nullness alone - {@link Persistable} makes that
 * explicit via {@link #isNew()}, using createdAt (set only by the
 * {@code @CreatedDate} listener on first persist) as the signal. Without
 * this, saveAndFlush() on a fresh profile routes through merge() instead of
 * persist() and Hibernate throws on the unpersisted @MapsId association.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "rider_profile")
@EntityListeners(AuditingEntityListener.class)
public class RiderProfile implements Persistable<UUID> {

    @Id
    @Column(name = "rider_id")
    private UUID riderId;

    @OneToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "rider_id")
    private Rider rider;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "recovery_phone")
    private String recoveryPhone;

    @Column(name = "recovery_phone_masked", length = 32)
    private String recoveryPhoneMasked;

    @Column(name = "recovery_phone_verified_at")
    private Instant recoveryPhoneVerifiedAt;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "city", length = 80)
    private String city;

    @Column(name = "state", length = 80)
    private String state;

    @Column(name = "pincode", length = 10)
    private String pincode;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "licence_number")
    private String licenceNumber;

    @Column(name = "licence_number_masked", length = 64)
    private String licenceNumberMasked;

    @Column(name = "licence_expiry")
    private LocalDate licenceExpiry;

    @Column(name = "blood_group", length = 5)
    private String bloodGroup;

    @Column(name = "preferred_language", nullable = false, length = 2)
    private String preferredLanguage = "en";

    @Column(name = "monthly_income_goal", precision = 12, scale = 2)
    private BigDecimal monthlyIncomeGoal;

    @Column(name = "avatar_key")
    private String avatarKey;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Override
    public UUID getId() {
        return riderId;
    }

    @Override
    public boolean isNew() {
        return createdAt == null;
    }
}
