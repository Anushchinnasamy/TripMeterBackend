package com.tripmeter.rider;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiderProfileRepository extends JpaRepository<RiderProfile, UUID> {

    List<RiderProfile> findByCity(String city);
}
