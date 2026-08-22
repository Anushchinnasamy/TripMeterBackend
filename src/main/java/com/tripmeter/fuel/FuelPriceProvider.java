package com.tripmeter.fuel;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * A live external source of today's state-level petrol price. A real
 * interface specifically so it can be swapped for a test double - same
 * reason {@code document.StorageService} exists - since there's no live
 * provider configured or verified in this environment (no credentials
 * available, same situation Phase 5 documented for R2). {@code FuelPriceService}
 * treats a failed or empty result the same way regardless of cause (network
 * error, unconfigured, provider down): fall back to the cache.
 */
public interface FuelPriceProvider {

    Optional<BigDecimal> fetchCurrentPrice(String state);
}
