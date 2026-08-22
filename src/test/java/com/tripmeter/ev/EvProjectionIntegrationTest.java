package com.tripmeter.ev;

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

class EvProjectionIntegrationTest extends AbstractIntegrationTest {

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

    private ResponseEntity<Map> requestProjection(RiderContext ctx, String vehicleId) {
        Map<String, Object> body = Map.of(
                "evPrice", 150000.0, "evEfficiencyKmPerKwh", 50.0, "electricityTariffPerUnit", 8.0,
                "evMaintenanceRatePerKm", 0.25);
        return restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId + "/ev-projection", HttpMethod.POST,
                new HttpEntity<>(body, ctx.headers()), Map.class);
    }

    @Test
    void noFuelHistoryYetReturnsInsufficientDataNotAFabricatedNumber() {
        RiderContext ctx = setUpRider();
        ResponseEntity<Map> response = requestProjection(ctx, ctx.vehicleId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("reason")).isEqualTo("INSUFFICIENT_DATA");
        assertThat(response.getBody().get("breakevenKm")).isNull();
    }

    @Test
    void realFuelAndShiftHistoryProducesARealBreakevenProjection() {
        RiderContext ctx = setUpRider();

        // Two fuel fill-ups to give the mileage engine a real interval to compute from.
        Instant fill1 = Instant.parse("2026-03-01T04:00:00Z");
        Map<String, Object> fuel1 = Map.of(
                "vehicleId", ctx.vehicleId(), "filledAt", fill1.toString(), "odometer", 0.0, "litres", 10.0,
                "pricePerLitre", 100.0, "totalAmount", 1000.0, "isTankFull", true, "clientUuid", UUID.randomUUID().toString());
        restTemplate.exchange("/api/v1/fuel-entries", HttpMethod.POST,
                new HttpEntity<>(fuel1, ctx.headers()), Map.class);

        Instant fill2 = fill1.plusSeconds(86400);
        Map<String, Object> fuel2 = Map.of(
                "vehicleId", ctx.vehicleId(), "filledAt", fill2.toString(), "odometer", 400.0, "litres", 10.0,
                "pricePerLitre", 100.0, "totalAmount", 1000.0, "isTankFull", true, "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> fuel2Response = restTemplate.exchange(
                "/api/v1/fuel-entries", HttpMethod.POST,
                new HttpEntity<>(fuel2, ctx.headers()), Map.class);
        assertThat(fuel2Response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        Instant fill3 = fill2.plusSeconds(86400);
        Map<String, Object> fuel3 = Map.of(
                "vehicleId", ctx.vehicleId(), "filledAt", fill3.toString(), "odometer", 800.0, "litres", 10.0,
                "pricePerLitre", 100.0, "totalAmount", 1000.0, "isTankFull", true, "clientUuid", UUID.randomUUID().toString());
        restTemplate.exchange("/api/v1/fuel-entries", HttpMethod.POST,
                new HttpEntity<>(fuel3, ctx.headers()), Map.class);

        // A recent shift so the trailing-30-day monthly distance is nonzero.
        Instant shiftStart = Instant.now().minusSeconds(3600);
        Map<String, Object> shiftBody = Map.of(
                "vehicleId", ctx.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", shiftStart.toString(), "endedAt", Instant.now().toString(),
                "grossEarnings", 500.0, "startOdometer", 800.0, "endOdometer", 850.0,
                "clientUuid", UUID.randomUUID().toString());
        restTemplate.exchange("/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(shiftBody, ctx.headers()), Map.class);

        ResponseEntity<Map> response = requestProjection(ctx, ctx.vehicleId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("reason")).isNull();
        assertThat(response.getBody().get("currentCostPerKm")).isNotNull();
        assertThat(new BigDecimal(response.getBody().get("monthlyDistanceKm").toString())).isEqualByComparingTo("50.00");
        assertThat(response.getBody().get("breakevenKm")).isNotNull();
        assertThat(response.getBody().get("breakevenMonths")).isNotNull();
    }

    @Test
    void anEvVehicleIsRejectedAsTheCurrentVehicle() {
        RiderContext ctx = setUpRider();
        Map<String, Object> evVehicleBody = Map.of(
                "nickname", "Chetak", "make", "Bajaj", "model", "Chetak", "type", "EV",
                "registrationNo", "TN11EV" + (int) (Math.random() * 9999), "batteryKwh", 3.0, "currentOdometer", 0.0);
        Map<String, Object> evVehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(evVehicleBody, ctx.headers()), Map.class).getBody();

        ResponseEntity<Map> response = requestProjection(ctx, (String) evVehicle.get("id"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code")).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void crossTenantCannotProjectAgainstAnotherRidersVehicle() {
        RiderContext ctx = setUpRider();
        RiderContext otherRider = setUpRider();

        ResponseEntity<Map> response = requestProjection(otherRider, ctx.vehicleId());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
