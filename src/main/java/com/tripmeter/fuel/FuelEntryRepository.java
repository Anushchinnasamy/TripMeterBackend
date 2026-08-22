package com.tripmeter.fuel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FuelEntryRepository extends JpaRepository<FuelEntry, UUID> {

    Optional<FuelEntry> findByRiderIdAndClientUuid(UUID riderId, UUID clientUuid);

    List<FuelEntry> findByVehicleIdOrderByFilledAtAsc(UUID vehicleId);

    List<FuelEntry> findByRiderId(UUID riderId);
}
