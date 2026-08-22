package com.tripmeter.monthly;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.math.BigDecimal;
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

class MonthlyLedgerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private record RiderContext(HttpHeaders headers, String vehicleId, String platformId) {
    }

    private RiderContext setUpRider() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map registerBody = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) registerBody.get("accessToken"));

        Map<String, Object> vehicleBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11AB" + (int) (Math.random() * 9999), "tankCapacityL", 13.0, "currentOdometer", 0.0);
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
                "vehicleId", ctx.vehicleId(),
                "platformId", ctx.platformId(),
                "startedAt", start.toString(),
                "endedAt", start.plusSeconds(7200).toString(),
                "grossEarnings", gross,
                "startOdometer", startOdo,
                "endOdometer", endOdo,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void derivedEntryIsComputedFromRealShiftsAndGrowthComparesTwoMonths() {
        RiderContext ctx = setUpRider();

        Instant marchShift = Instant.parse("2026-03-15T04:00:00Z");
        createShift(ctx, marchShift, 1000.0, 0.0, 40.0);

        ResponseEntity<Map> marchDerived = restTemplate.exchange(
                "/api/v1/monthly/derived?yearMonth=2026-03", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(marchDerived.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(marchDerived.getBody().get("source")).isEqualTo("DERIVED");
        assertThat(new BigDecimal(marchDerived.getBody().get("grossEarnings").toString())).isEqualByComparingTo("1000.00");
        assertThat(marchDerived.getBody().get("workingDays")).isEqualTo(1);

        Instant aprilShift = Instant.parse("2026-04-10T04:00:00Z");
        createShift(ctx, aprilShift, 1500.0, 40.0, 80.0);

        ResponseEntity<Map> growth = restTemplate.exchange(
                "/api/v1/monthly/growth?yearMonth=2026-04", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(growth.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(growth.getBody().get("reason")).isNull();
        assertThat(growth.getBody().get("growthPercent")).isNotNull();
    }

    @Test
    void monthWithNoShiftsHasNoDerivedEntryAndGrowthHasNoBaseline() {
        RiderContext ctx = setUpRider();

        ResponseEntity<Map> derived = restTemplate.exchange(
                "/api/v1/monthly/derived?yearMonth=2020-01", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(derived.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        Instant shift = Instant.parse("2026-05-05T04:00:00Z");
        createShift(ctx, shift, 900.0, 0.0, 30.0);

        ResponseEntity<Map> growth = restTemplate.exchange(
                "/api/v1/monthly/growth?yearMonth=2026-05", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(growth.getBody().get("reason")).isEqualTo("NO_BASELINE");
        assertThat(growth.getBody().get("previousNetEarnings")).isNull();
    }

    @Test
    void manualEntryOverridesDerivedForGrowthComparison() {
        RiderContext ctx = setUpRider();

        // A manual entry for a month with no shift data at all (e.g. before the rider used the app)
        Map<String, Object> manualBody = Map.of(
                "yearMonth", "2026-06",
                "grossEarnings", 20000.0,
                "totalExpenses", 5000.0,
                "netEarnings", 15000.0,
                "workingDays", 25,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> manualCreated = restTemplate.exchange(
                "/api/v1/monthly/manual", HttpMethod.POST, new HttpEntity<>(manualBody, ctx.headers()), Map.class);
        assertThat(manualCreated.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(manualCreated.getBody().get("source")).isEqualTo("MANUAL");

        // Duplicate manual entry for the same month is rejected
        ResponseEntity<Map> duplicate = restTemplate.exchange(
                "/api/v1/monthly/manual", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "yearMonth", "2026-06", "grossEarnings", 1.0, "totalExpenses", 0.0, "netEarnings", 1.0,
                        "workingDays", 1, "clientUuid", UUID.randomUUID().toString()), ctx.headers()),
                Map.class);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        Instant julyShift = Instant.parse("2026-07-10T04:00:00Z");
        createShift(ctx, julyShift, 16500.0, 0.0, 40.0);

        ResponseEntity<Map> growth = restTemplate.exchange(
                "/api/v1/monthly/growth?yearMonth=2026-07", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        // previous month's net comes from the MANUAL entry (15000.00), not a derived zero
        assertThat(new BigDecimal(growth.getBody().get("previousNetEarnings").toString())).isEqualByComparingTo("15000.00");
    }

    @Test
    void listReturnsEveryEntryForTheRider() {
        RiderContext ctx = setUpRider();
        Instant shift = Instant.parse("2026-08-01T04:00:00Z");
        createShift(ctx, shift, 700.0, 0.0, 20.0);
        restTemplate.exchange(
                "/api/v1/monthly/derived?yearMonth=2026-08", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);

        ResponseEntity<List> list = restTemplate.exchange(
                "/api/v1/monthly", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(list.getBody()).hasSize(1);
    }
}
