package com.tripmeter.fuel;

import com.tripmeter.common.IndiaTime;
import com.tripmeter.fuel.dto.FuelPriceResponse;
import com.tripmeter.rider.RiderProfileQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A rider's suggested petrol price for today, purely advisory - it never
 * writes into a fuel entry itself. {@code CreateFuelEntryRequest.pricePerLitre}
 * stays a mandatory, rider-entered field (the receipt price actually paid,
 * an immutable raw entry) regardless of what this returns; the frontend can
 * use this to pre-fill that field, nothing more.
 */
@Service
@RequiredArgsConstructor
public class FuelPriceService {

    private static final String SOURCE_LIVE = "LIVE";
    private static final String SOURCE_CACHED = "CACHED";

    private final RiderProfileQueryService riderProfileQueryService;
    private final FuelPriceProvider fuelPriceProvider;
    private final FuelPriceRepository fuelPriceRepository;

    @Transactional
    public FuelPriceResponse getSuggestedPrice(UUID riderId) {
        String state = riderProfileQueryService.getState(riderId);
        if (state == null || state.isBlank()) {
            return new FuelPriceResponse(null, null, null, null, "NOT_CONFIGURED");
        }

        Optional<BigDecimal> live = fuelPriceProvider.fetchCurrentPrice(state);
        if (live.isPresent()) {
            LocalDate today = IndiaTime.today();
            cacheTodaysPrice(state, live.get(), today);
            return new FuelPriceResponse(state, live.get(), today, SOURCE_LIVE, null);
        }

        return fuelPriceRepository.findFirstByStateOrderByEffectiveDateDesc(state)
                .map(cached -> new FuelPriceResponse(
                        state, cached.getPricePerLitre(), cached.getEffectiveDate(), SOURCE_CACHED, null))
                .orElseGet(() -> new FuelPriceResponse(state, null, null, null, "INSUFFICIENT_DATA"));
    }

    private void cacheTodaysPrice(String state, BigDecimal pricePerLitre, LocalDate today) {
        FuelPrice row = fuelPriceRepository.findFirstByStateOrderByEffectiveDateDesc(state)
                .filter(p -> p.getEffectiveDate().equals(today))
                .orElseGet(FuelPrice::new);
        row.setState(state);
        row.setPricePerLitre(pricePerLitre);
        row.setEffectiveDate(today);
        row.setSource(SOURCE_LIVE);
        row.setFetchedAt(Instant.now());
        fuelPriceRepository.save(row);
    }
}
