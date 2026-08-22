package com.tripmeter.fuel;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.math.BigDecimal;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls a configurable external fuel-price endpoint. No specific provider
 * has been chosen or contracted with at this point in the build - this
 * project's own deployment plan (Render free tier, no paid API budget
 * committed yet) leaves that an open decision, so {@code tripmeter.fuel-price.provider-url}
 * is blank by default in every profile, same placeholder-until-configured
 * pattern as {@code tripmeter.r2.*} in Phase 5. Expects a minimal JSON
 * contract - {@code {"pricePerLitre": 106.50}} - documented here rather than
 * against a real vendor's API, since none is chosen yet; adjust this class
 * (not its interface or caller) once a real provider is selected.
 *
 * <p>{@code @CircuitBreaker}/{@code @Retry} are resilience4j-spring-boot3, a
 * dependency Phase 0 pulled in but nothing had used until now - exactly the
 * kind of "sitting there since Phase 0" signal Phases 13 and 15 also found
 * for ShedLock and the benchmark {@code ErrorCode} values.
 */
@Slf4j
@Component
public class HttpFuelPriceProvider implements FuelPriceProvider {

    private static final String INSTANCE_NAME = "fuelPriceProvider";

    private final RestClient restClient;
    private final String providerUrl;
    private final String apiKey;

    public HttpFuelPriceProvider(
            RestClient.Builder restClientBuilder,
            @Value("${tripmeter.fuel-price.provider-url}") String providerUrl,
            @Value("${tripmeter.fuel-price.api-key}") String apiKey) {
        this.restClient = restClientBuilder.build();
        this.providerUrl = providerUrl;
        this.apiKey = apiKey;
    }

    @Override
    @CircuitBreaker(name = INSTANCE_NAME, fallbackMethod = "unavailable")
    @Retry(name = INSTANCE_NAME)
    public Optional<BigDecimal> fetchCurrentPrice(String state) {
        if (providerUrl == null || providerUrl.isBlank()) {
            return Optional.empty();
        }

        FuelPriceApiResponse response = restClient.get()
                .uri(providerUrl + "?state={state}&key={key}", state, apiKey)
                .retrieve()
                .body(FuelPriceApiResponse.class);

        return response == null || response.pricePerLitre() == null
                ? Optional.empty()
                : Optional.of(response.pricePerLitre());
    }

    @SuppressWarnings("unused")
    private Optional<BigDecimal> unavailable(String state, Throwable throwable) {
        log.warn("Fuel price provider unavailable for state {}: {}", state, throwable.getMessage());
        return Optional.empty();
    }

    private record FuelPriceApiResponse(BigDecimal pricePerLitre) {
    }
}
