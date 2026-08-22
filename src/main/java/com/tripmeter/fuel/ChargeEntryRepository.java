package com.tripmeter.fuel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChargeEntryRepository extends JpaRepository<ChargeEntry, UUID> {

    Optional<ChargeEntry> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);

    List<ChargeEntry> findByVehicleIdOrderByChargedAtAsc(UUID vehicleId);

    List<ChargeEntry> findByRiderId(UUID riderId);
}
