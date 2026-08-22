package com.tripmeter.fuel;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FuelPriceRepository extends JpaRepository<FuelPrice, UUID> {

    Optional<FuelPrice> findFirstByStateOrderByEffectiveDateDesc(String state);
}
