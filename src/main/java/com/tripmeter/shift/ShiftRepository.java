package com.tripmeter.shift;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {

    Optional<Shift> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);
}
