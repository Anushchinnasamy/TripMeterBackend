package com.tripmeter.fuel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tripmeter.fuel.dto.FuelPriceResponse;
import com.tripmeter.rider.RiderProfileQueryService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FuelPriceServiceTest {

    @Mock
    private RiderProfileQueryService riderProfileQueryService;

    @Mock
    private FuelPriceProvider fuelPriceProvider;

    @Mock
    private FuelPriceRepository fuelPriceRepository;

    private FuelPriceService service;

    @BeforeEach
    void setUp() {
        service = new FuelPriceService(riderProfileQueryService, fuelPriceProvider, fuelPriceRepository);
    }

    @Test
    void noStateConfiguredReturnsNotConfiguredWithoutCallingTheProvider() {
        UUID riderId = UUID.randomUUID();
        when(riderProfileQueryService.getState(riderId)).thenReturn(null);

        FuelPriceResponse response = service.getSuggestedPrice(riderId);

        assertThat(response.reason()).isEqualTo("NOT_CONFIGURED");
        assertThat(response.pricePerLitre()).isNull();
    }

    @Test
    void liveProviderResultIsUsedAndCached() {
        UUID riderId = UUID.randomUUID();
        when(riderProfileQueryService.getState(riderId)).thenReturn("Tamil Nadu");
        when(fuelPriceProvider.fetchCurrentPrice("Tamil Nadu")).thenReturn(Optional.of(new BigDecimal("103.50")));
        when(fuelPriceRepository.findFirstByStateOrderByEffectiveDateDesc("Tamil Nadu")).thenReturn(Optional.empty());
        when(fuelPriceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        FuelPriceResponse response = service.getSuggestedPrice(riderId);

        assertThat(response.reason()).isNull();
        assertThat(response.source()).isEqualTo("LIVE");
        assertThat(response.pricePerLitre()).isEqualByComparingTo("103.50");
    }

    @Test
    void providerUnavailableFallsBackToTheMostRecentCachedPrice() {
        UUID riderId = UUID.randomUUID();
        when(riderProfileQueryService.getState(riderId)).thenReturn("Tamil Nadu");
        when(fuelPriceProvider.fetchCurrentPrice("Tamil Nadu")).thenReturn(Optional.empty());

        FuelPrice cached = new FuelPrice();
        cached.setState("Tamil Nadu");
        cached.setPricePerLitre(new BigDecimal("100.00"));
        cached.setEffectiveDate(LocalDate.now().minusDays(3));
        cached.setSource("LIVE");
        cached.setFetchedAt(Instant.now());
        when(fuelPriceRepository.findFirstByStateOrderByEffectiveDateDesc("Tamil Nadu")).thenReturn(Optional.of(cached));

        FuelPriceResponse response = service.getSuggestedPrice(riderId);

        assertThat(response.reason()).isNull();
        assertThat(response.source()).isEqualTo("CACHED");
        assertThat(response.pricePerLitre()).isEqualByComparingTo("100.00");
    }

    @Test
    void providerUnavailableWithNoCacheAtAllIsInsufficientData() {
        UUID riderId = UUID.randomUUID();
        when(riderProfileQueryService.getState(riderId)).thenReturn("Tamil Nadu");
        when(fuelPriceProvider.fetchCurrentPrice("Tamil Nadu")).thenReturn(Optional.empty());
        when(fuelPriceRepository.findFirstByStateOrderByEffectiveDateDesc("Tamil Nadu")).thenReturn(Optional.empty());

        FuelPriceResponse response = service.getSuggestedPrice(riderId);

        assertThat(response.reason()).isEqualTo("INSUFFICIENT_DATA");
        assertThat(response.pricePerLitre()).isNull();
    }
}
