package com.tripmeter.platform;

import com.tripmeter.common.BaseEntity;
import jakarta.persistence.Column;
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
@Table(name = "platform")
public class Platform extends BaseEntity {

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "is_system", nullable = false)
    private boolean system = false;

    /** Null for system-seeded platforms; set for a rider's own custom platform. */
    @Column(name = "rider_id")
    private UUID riderId;
}
