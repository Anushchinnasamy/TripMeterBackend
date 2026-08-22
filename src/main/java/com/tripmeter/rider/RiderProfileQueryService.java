package com.tripmeter.rider;

import java.util.List;
import java.util.UUID;

/**
 * The narrow read surface {@code benchmark} needs from {@code rider} - the
 * rider's own self-reported city, and which other riders share a city -
 * without importing {@link RiderProfile} directly. Same cross-feature
 * pattern as {@code vehicle.VehicleQueryService}.
 */
public interface RiderProfileQueryService {

    /** The rider's self-reported city, or {@code null} if they haven't set one. */
    String getCity(UUID riderId);

    /** Every rider who has set this exact city string on their profile. */
    List<UUID> getRiderIdsInCity(String city);
}
