package com.tripmeter.rider;

import jakarta.persistence.EntityManager;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entry point for other features (currently just {@code auth}) that need a
 * rider's supporting rows created without importing {@link RiderProfile}
 * directly - matches the "cross-feature access goes through a query/service
 * interface owned by the feature" pattern used elsewhere (e.g. shift's
 * ShiftQueryService).
 */
@Service
@RequiredArgsConstructor
public class RiderProvisioningService {

    private final RiderProfileRepository riderProfileRepository;
    private final EntityManager entityManager;

    @Transactional
    public void provisionProfile(UUID riderId) {
        RiderProfile profile = new RiderProfile();
        // getReference avoids an extra SELECT - @MapsId derives rider_profile's PK/FK
        // from this association, so it must be set (not just the plain riderId field).
        profile.setRider(entityManager.getReference(Rider.class, riderId));
        profile.setRiderId(riderId);
        profile.setPreferredLanguage("en");
        riderProfileRepository.save(profile);
    }
}
