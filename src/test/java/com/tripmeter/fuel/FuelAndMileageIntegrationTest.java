package com.tripmeter.fuel;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

class FuelAndMileageIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private record RiderContext(HttpHeaders headers, String petrolVehicleId, String evVehicleId) {
    }

    private RiderContext setUpRider() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map registerBody = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) registerBody.get("accessToken"));

        Map<String, Object> petrolBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11P" + (int) (Math.random() * 99999), "tankCapacityL", 13.0, "currentOdometer", 0.0);
        Map<String, Object> petrolVehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(petrolBody, headers), Map.class).getBody();

        Map<String, Object> evBody = Map.of(
                "nickname", "Chetak", "make", "Bajaj", "model", "Chetak", "type", "EV",
                "registrationNo", "TN11E" + (int) (Math.random() * 99999), "batteryKwh", 3.0, "currentOdometer", 0.0);
        Map<String, Object> evVehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(evBody, headers), Map.class).getBody();

        return new RiderContext(headers, (String) petrolVehicle.get("id"), (String) evVehicle.get("id"));
    }

    private Map<String, Object> fuelBody(String vehicleId, Instant filledAt, double odometer, double litres, boolean tankFull, double price) {
        return new java.util.HashMap<>(Map.of(
                "vehicleId", vehicleId,
                "filledAt", filledAt.toString(),
                "odometer", odometer,
                "litres", litres,
                "pricePerLitre", price,
                "totalAmount", litres * price,
                "isTankFull", tankFull,
                "clientUuid", UUID.randomUUID().toString()));
    }

    private ResponseEntity<Map> postFuel(RiderContext ctx, Map<String, Object> body) {
        return restTemplate.exchange("/api/v1/fuel-entries", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
    }

    @Test
    void createListAndDeleteFuelEntriesRoundTrip() {
        RiderContext ctx = setUpRider();
        Instant now = Instant.now();

        ResponseEntity<Map> created = postFuel(ctx, fuelBody(ctx.petrolVehicleId(), now, 100, 8, true, 100));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String entryId = (String) created.getBody().get("id");

        ResponseEntity<List> list = restTemplate.exchange(
                "/api/v1/fuel-entries?vehicleId=" + ctx.petrolVehicleId(), HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), List.class);
        assertThat(list.getBody()).hasSize(1);

        ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                "/api/v1/fuel-entries/" + entryId, HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<List> listAfterDelete = restTemplate.exchange(
                "/api/v1/fuel-entries?vehicleId=" + ctx.petrolVehicleId(), HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), List.class);
        assertThat(listAfterDelete.getBody()).isEmpty();
    }

    @Test
    void rejectsAFuelEntryWithOdometerBelowTheVehiclesCurrentValue() {
        RiderContext ctx = setUpRider();
        Instant now = Instant.now();
        assertThat(postFuel(ctx, fuelBody(ctx.petrolVehicleId(), now, 500, 8, true, 100)).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> regressed = restTemplate.exchange("/api/v1/fuel-entries", HttpMethod.POST,
                new HttpEntity<>(fuelBody(ctx.petrolVehicleId(), now.plusSeconds(3600), 300, 5, true, 100), ctx.headers()),
                String.class);
        assertThat(regressed.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(regressed.getBody()).contains("ODOMETER_REGRESSION");
    }

    @Test
    void fuelEntryCreationIsIdempotentOnClientUuid() {
        RiderContext ctx = setUpRider();
        Map<String, Object> body = fuelBody(ctx.petrolVehicleId(), Instant.now(), 100, 8, true, 100);

        ResponseEntity<Map> first = postFuel(ctx, body);
        ResponseEntity<Map> second = postFuel(ctx, body);

        assertThat(second.getBody().get("id")).isEqualTo(first.getBody().get("id"));
    }

    @Test
    void mileageEndpointReturnsInsufficientDataWithFewerThanTwoIntervals() {
        RiderContext ctx = setUpRider();
        postFuel(ctx, fuelBody(ctx.petrolVehicleId(), Instant.now(), 100, 8, true, 100));

        ResponseEntity<Map> mileage = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.petrolVehicleId() + "/mileage", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);

        assertThat(mileage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mileage.getBody().get("rollingValue")).isNull();
        assertThat(mileage.getBody().get("rollingValueReason")).isEqualTo("INSUFFICIENT_DATA");
        assertThat(mileage.getBody().get("unit")).isEqualTo("KM_PER_LITRE");
    }

    @Test
    void mileageEndpointComputesRollingMileageAndCostFromRealFuelEntries() {
        RiderContext ctx = setUpRider();
        Instant t0 = Instant.now().minus(10, ChronoUnit.DAYS);

        // 3 full-tank fills -> 2 valid intervals. rollingMileage needs >= 2 intervals
        // (not just >= 2 entries) per the spec's "fewer than 2 valid intervals" rule -
        // a single pair of fill-ups only ever produces one interval.
        postFuel(ctx, fuelBody(ctx.petrolVehicleId(), t0, 1000, 8, true, 100));
        postFuel(ctx, fuelBody(ctx.petrolVehicleId(), t0.plus(3, ChronoUnit.DAYS), 1400, 32, true, 100));
        postFuel(ctx, fuelBody(ctx.petrolVehicleId(), t0.plus(6, ChronoUnit.DAYS), 1800, 40, true, 110));

        ResponseEntity<Map> mileage = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.petrolVehicleId() + "/mileage", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);

        assertThat(mileage.getStatusCode()).isEqualTo(HttpStatus.OK);
        // interval1: 400km/32L=12.5, interval2: 400km/40L=10.0 -> weighted avg = (12.5*400+10*400)/800 = 11.250
        assertThat(new BigDecimal(mileage.getBody().get("rollingValue").toString())).isEqualByComparingTo("11.250");
        // costPerKm = latest price (110) / rolling mileage (11.25) = 9.78
        assertThat(new BigDecimal(mileage.getBody().get("costPerKm").toString())).isEqualByComparingTo("9.78");
        assertThat((List) mileage.getBody().get("intervals")).hasSize(2);
    }

    private Map<String, Object> chargeBody(String vehicleId, Instant chargedAt, double odometer, double unitsKwh, double socBefore, double socAfter, double tariff) {
        return new java.util.HashMap<>(Map.of(
                "vehicleId", vehicleId,
                "chargedAt", chargedAt.toString(),
                "odometer", odometer,
                "unitsKwh", unitsKwh,
                "tariffPerUnit", tariff,
                "socBeforePct", socBefore,
                "socAfterPct", socAfter,
                "source", "HOME",
                "clientUuid", UUID.randomUUID().toString()));
    }

    @Test
    void chargeEntryRejectsNonIncreasingSoc() {
        RiderContext ctx = setUpRider();
        ResponseEntity<String> response = restTemplate.exchange("/api/v1/charge-entries", HttpMethod.POST,
                new HttpEntity<>(chargeBody(ctx.evVehicleId(), Instant.now(), 100, 2.0, 80, 80, 8.0), ctx.headers()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("VALIDATION_ERROR");
    }

    @Test
    void evMileageEndpointComputesEfficiencyFromRealChargeEntries() {
        RiderContext ctx = setUpRider();
        Instant t0 = Instant.now().minus(10, ChronoUnit.DAYS);

        // First charge - baseline, no interval yet.
        restTemplate.exchange("/api/v1/charge-entries", HttpMethod.POST,
                new HttpEntity<>(chargeBody(ctx.evVehicleId(), t0, 1000, 2.0, 20, 90, 8.0), ctx.headers()), Map.class);
        // Second charge, 150 km later - this closes an interval.
        ResponseEntity<Map> second = restTemplate.exchange("/api/v1/charge-entries", HttpMethod.POST,
                new HttpEntity<>(chargeBody(ctx.evVehicleId(), t0.plus(2, ChronoUnit.DAYS), 1150, 1.8, 20, 80, 8.0), ctx.headers()), Map.class);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<Map> mileage = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.evVehicleId() + "/mileage", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);

        assertThat(mileage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mileage.getBody().get("unit")).isEqualTo("KM_PER_KWH");
        // Only 1 interval exists - still fewer than 2, so rolling value is insufficient data.
        assertThat(mileage.getBody().get("rollingValueReason")).isEqualTo("INSUFFICIENT_DATA");
        assertThat((List) mileage.getBody().get("intervals")).hasSize(1);
    }

    @Test
    void riderCannotAccessAnotherRidersFuelEntriesOrMileageByGuessingVehicleId() {
        RiderContext ctxB = setUpRider();
        postFuel(ctxB, fuelBody(ctxB.petrolVehicleId(), Instant.now(), 100, 8, true, 100));

        RiderContext ctxA = setUpRider();

        ResponseEntity<String> listAttempt = restTemplate.exchange(
                "/api/v1/fuel-entries?vehicleId=" + ctxB.petrolVehicleId(), HttpMethod.GET,
                new HttpEntity<>(ctxA.headers()), String.class);
        assertThat(listAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> mileageAttempt = restTemplate.exchange(
                "/api/v1/vehicles/" + ctxB.petrolVehicleId() + "/mileage", HttpMethod.GET,
                new HttpEntity<>(ctxA.headers()), String.class);
        assertThat(mileageAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> createAttempt = restTemplate.exchange("/api/v1/fuel-entries", HttpMethod.POST,
                new HttpEntity<>(fuelBody(ctxB.petrolVehicleId(), Instant.now(), 200, 8, true, 100), ctxA.headers()),
                String.class);
        assertThat(createAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
