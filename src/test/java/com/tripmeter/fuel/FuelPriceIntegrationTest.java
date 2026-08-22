package com.tripmeter.fuel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.tripmeter.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class FuelPriceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @MockBean
    private FuelPriceProvider fuelPriceProvider;

    private HttpHeaders registerAndAuthHeaders() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map body = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) body.get("accessToken"));
        return headers;
    }

    private void setState(HttpHeaders headers, String state) {
        Map<String, Object> profileBody = Map.of("fullName", "Test Rider", "state", state, "preferredLanguage", "en");
        restTemplate.exchange("/api/v1/me", HttpMethod.PUT, new HttpEntity<>(profileBody, headers), Map.class);
    }

    @Test
    void noStateSetReturnsNotConfigured() {
        HttpHeaders headers = registerAndAuthHeaders();
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/fuel-price/suggested", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("reason")).isEqualTo("NOT_CONFIGURED");
    }

    @Test
    void liveProviderPriceIsReturnedAndPersistedForReuse() {
        HttpHeaders headers = registerAndAuthHeaders();
        setState(headers, "Tamil Nadu");
        when(fuelPriceProvider.fetchCurrentPrice(anyString())).thenReturn(Optional.of(new BigDecimal("102.75")));

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/fuel-price/suggested", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("source")).isEqualTo("LIVE");
        assertThat(new BigDecimal(response.getBody().get("pricePerLitre").toString())).isEqualByComparingTo("102.75");
    }

    @Test
    void providerFailureWithNoCacheYetIsInsufficientData() {
        HttpHeaders headers = registerAndAuthHeaders();
        setState(headers, "Karnataka");
        when(fuelPriceProvider.fetchCurrentPrice(anyString())).thenReturn(Optional.empty());

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/fuel-price/suggested", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("reason")).isEqualTo("INSUFFICIENT_DATA");
    }

    @Test
    void aLaterProviderFailureFallsBackToTheEarlierCachedValue() {
        HttpHeaders headers = registerAndAuthHeaders();
        setState(headers, "Kerala");

        when(fuelPriceProvider.fetchCurrentPrice(anyString())).thenReturn(Optional.of(new BigDecimal("99.00")));
        ResponseEntity<Map> firstResponse = restTemplate.exchange(
                "/api/v1/fuel-price/suggested", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(firstResponse.getBody().get("source")).isEqualTo("LIVE");

        when(fuelPriceProvider.fetchCurrentPrice(anyString())).thenReturn(Optional.empty());
        ResponseEntity<Map> secondResponse = restTemplate.exchange(
                "/api/v1/fuel-price/suggested", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(secondResponse.getBody().get("source")).isEqualTo("CACHED");
        assertThat(new BigDecimal(secondResponse.getBody().get("pricePerLitre").toString())).isEqualByComparingTo("99.00");
    }
}
