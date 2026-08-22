package com.tripmeter.benchmark;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class BenchmarkIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private record RiderContext(HttpHeaders headers, String vehicleId, String platformId) {
    }

    private RiderContext setUpRiderInCity(String city) {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map registerBody = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) registerBody.get("accessToken"));

        Map<String, Object> profileBody = Map.of(
                "fullName", "Test Rider", "city", city, "preferredLanguage", "en");
        restTemplate.exchange("/api/v1/me", HttpMethod.PUT, new HttpEntity<>(profileBody, headers), Map.class);

        Map<String, Object> vehicleBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11AB" + (int) (Math.random() * 99999), "tankCapacityL", 13.0, "currentOdometer", 0.0);
        Map<String, Object> vehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(vehicleBody, headers), Map.class).getBody();

        ResponseEntity<List> platforms = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        String platformId = (String) ((Map<?, ?>) platforms.getBody().stream()
                .filter(p -> "SWIGGY".equals(((Map<?, ?>) p).get("code")))
                .findFirst().orElseThrow()).get("id");

        return new RiderContext(headers, (String) vehicle.get("id"), platformId);
    }

    private void createShift(RiderContext ctx, Instant start, double gross, double startOdo, double endOdo) {
        Map<String, Object> body = Map.of(
                "vehicleId", ctx.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", start.toString(), "endedAt", start.plusSeconds(7200).toString(),
                "grossEarnings", gross, "startOdometer", startOdo, "endOdometer", endOdo,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private ResponseEntity<Map> getBenchmark(RiderContext ctx, String periodStart, String periodEnd) {
        return restTemplate.exchange(
                "/api/v1/benchmarks/city?platformId=" + ctx.platformId()
                        + "&periodStart=" + periodStart + "&periodEnd=" + periodEnd,
                HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
    }

    private RiderContext setUpRiderWithoutCity() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map registerBody = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) registerBody.get("accessToken"));

        Map<String, Object> vehicleBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11AB" + (int) (Math.random() * 99999), "tankCapacityL", 13.0, "currentOdometer", 0.0);
        Map<String, Object> vehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(vehicleBody, headers), Map.class).getBody();

        ResponseEntity<List> platforms = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        String platformId = (String) ((Map<?, ?>) platforms.getBody().stream()
                .filter(p -> "SWIGGY".equals(((Map<?, ?>) p).get("code")))
                .findFirst().orElseThrow()).get("id");

        return new RiderContext(headers, (String) vehicle.get("id"), platformId);
    }

    @Test
    void riderWithNoCitySetGetsNotConfigured() {
        RiderContext ctx = setUpRiderWithoutCity();
        ResponseEntity<Map> response = getBenchmark(ctx, "2026-03-02", "2026-03-08");
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("reason")).isEqualTo("NOT_CONFIGURED");
        assertThat(response.getBody().get("p50NetPerHour")).isNull();
    }

    @Test
    void fewerThanFiveRidersInACityIsInsufficientCohortThenBecomesARealBenchmarkAtFive() {
        String city = "Coimbatore-" + UUID.randomUUID();
        String periodStart = "2026-03-02";
        String periodEnd = "2026-03-08";
        Instant shiftStart = Instant.parse("2026-03-03T04:00:00Z");

        RiderContext first = setUpRiderInCity(city);
        createShift(first, shiftStart, 1000.0, 0.0, 40.0);

        ResponseEntity<Map> insufficientResponse = getBenchmark(first, periodStart, periodEnd);
        assertThat(insufficientResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(insufficientResponse.getBody().get("reason")).isEqualTo("INSUFFICIENT_COHORT");
        assertThat(insufficientResponse.getBody().get("riderCount")).isEqualTo(1);

        // Bring the cohort up to the k-anonymity floor (5).
        for (int i = 0; i < 4; i++) {
            RiderContext rider = setUpRiderInCity(city);
            createShift(rider, shiftStart, 800.0 + (i * 50), 0.0, 40.0);
        }

        ResponseEntity<Map> realResponse = getBenchmark(first, periodStart, periodEnd);
        assertThat(realResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(realResponse.getBody().get("reason")).isNull();
        assertThat(realResponse.getBody().get("riderCount")).isEqualTo(5);
        assertThat(realResponse.getBody().get("p50NetPerHour")).isNotNull();
        assertThat(realResponse.getBody().get("p25NetPerHour")).isNotNull();
        assertThat(realResponse.getBody().get("p75NetPerHour")).isNotNull();
    }

    @Test
    void ridersInDifferentCitiesDoNotContributeToEachOthersCohort() {
        String cityA = "CityA-" + UUID.randomUUID();
        String cityB = "CityB-" + UUID.randomUUID();
        String periodStart = "2026-04-06";
        String periodEnd = "2026-04-12";
        Instant shiftStart = Instant.parse("2026-04-07T04:00:00Z");

        RiderContext riderInA = setUpRiderInCity(cityA);
        createShift(riderInA, shiftStart, 1000.0, 0.0, 40.0);
        for (int i = 0; i < 4; i++) {
            RiderContext rider = setUpRiderInCity(cityB);
            createShift(rider, shiftStart, 1000.0, 0.0, 40.0);
        }

        ResponseEntity<Map> response = getBenchmark(riderInA, periodStart, periodEnd);
        assertThat(response.getBody().get("reason")).isEqualTo("INSUFFICIENT_COHORT");
        assertThat(response.getBody().get("riderCount")).isEqualTo(1);
    }
}
