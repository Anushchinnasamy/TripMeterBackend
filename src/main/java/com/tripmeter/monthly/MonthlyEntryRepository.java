package com.tripmeter.monthly;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonthlyEntryRepository extends JpaRepository<MonthlyEntry, UUID> {

    Optional<MonthlyEntry> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);
}
