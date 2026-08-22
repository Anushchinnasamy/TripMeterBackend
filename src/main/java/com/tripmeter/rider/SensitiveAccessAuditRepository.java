package com.tripmeter.rider;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensitiveAccessAuditRepository extends JpaRepository<SensitiveAccessAudit, UUID> {
}
