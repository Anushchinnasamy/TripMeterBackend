package com.tripmeter.rider;

import java.util.List;
import java.util.UUID;

/**
 * The narrow read surface other features need from {@code rider} - the
 * rider's own self-reported city/state, and which other riders share a city -
 * without importing {@link RiderProfile} directly. Same cross-feature
 * pattern as {@code vehicle.VehicleQueryService}.
 */
public interface RiderProfileQueryService {

    /** The rider's self-reported city, or {@code null} if they haven't set one. */
    String getCity(UUID riderId);

    /** Every rider who has set this exact city string on their profile. */
    List<UUID> getRiderIdsInCity(String city);

    /** The rider's self-reported state, or {@code null} if they haven't set one. */
    String getState(UUID riderId);

    /** The rider's login email - always present, unlike the self-reported profile fields above. */
    String getEmail(UUID riderId);
}
