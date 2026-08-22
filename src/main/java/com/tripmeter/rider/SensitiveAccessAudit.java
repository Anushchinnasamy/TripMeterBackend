package com.tripmeter.rider;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Written every time {@code POST /api/v1/me/reveal} discloses an encrypted field. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sensitive_access_audit")
public class SensitiveAccessAudit {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "rider_id", nullable = false)
    private UUID riderId;

    @Column(name = "field_name", nullable = false, length = 60)
    private String fieldName;

    @Column(name = "accessed_at", nullable = false)
    private Instant accessedAt;

    @Column(name = "ip_hash", nullable = false, length = 128)
    private String ipHash;
}
