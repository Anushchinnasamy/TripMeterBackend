package com.tripmeter.platform;

import java.util.UUID;

/** What other features (starting with {@code shift}) are allowed to know about a platform. */
public interface PlatformQueryService {

    /** True for a system platform, or a custom platform owned by this rider. */
    boolean isUsableByRider(UUID platformId, UUID riderId);
}
