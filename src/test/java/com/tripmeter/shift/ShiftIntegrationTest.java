package com.tripmeter.shift;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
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

class ShiftIntegrationTest extends AbstractIntegrationTest {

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

    private Map<String, Object> shiftBody(RiderContext ctx, Instant start, Instant end, double startOdo, double endOdo, UUID clientUuid) {
        return new java.util.HashMap<>(Map.of(
                "vehicleId", ctx.vehicleId(),
                "platformId", ctx.platformId(),
                "startedAt", start.toString(),
                "endedAt", end.toString(),
                "grossEarnings", 500.0,
                "startOdometer", startOdo,
                "endOdometer", endOdo,
                "clientUuid", clientUuid.toString()));
    }

    private ResponseEntity<Map> postShift(RiderContext ctx, Map<String, Object> body) {
        return restTemplate.exchange("/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
    }

    @Test
    void aWeekOfShiftsLogsAndReadsBackCorrectlyThroughCursorPagination() {
        RiderContext ctx = setUpRider();
        Instant now = Instant.now().minus(7, ChronoUnit.DAYS);

        for (int day = 0; day < 7; day++) {
            Instant start = now.plus(day, ChronoUnit.DAYS);
            Instant end = start.plus(2, ChronoUnit.HOURS);
            double startOdo = day * 50.0;
            double endOdo = startOdo + 40.0;
            ResponseEntity<Map> response = postShift(ctx, shiftBody(ctx, start, end, startOdo, endOdo, UUID.randomUUID()));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        }

        List<Map<String, Object>> all = new java.util.ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            String url = "/api/v1/shifts?limit=3" + (cursor != null ? "&cursor=" + cursor : "");
            ResponseEntity<Map> page = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
            assertThat(page.getStatusCode()).isEqualTo(HttpStatus.OK);
            all.addAll((List<Map<String, Object>>) page.getBody().get("items"));
            cursor = (String) page.getBody().get("nextCursor");
            pages++;
        } while (cursor != null && pages < 10);

        assertThat(all).hasSize(7);
        // Vehicle's current odometer should now reflect the highest end odometer seen (day 6: 340.0).
        ResponseEntity<Map> vehicle = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.vehicleId(), HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(new java.math.BigDecimal(vehicle.getBody().get("currentOdometer").toString()))
                .isEqualByComparingTo("340.00");
    }

    @Test
    void rejectsEndBeforeStart() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        ResponseEntity<String> response = restTemplate.exchange("/api/v1/shifts", HttpMethod.POST,
                new HttpEntity<>(shiftBody(ctx, start, start.minusSeconds(3600), 0, 10, UUID.randomUUID()), ctx.headers()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("VALIDATION_ERROR");
    }

    @Test
    void rejectsOdometerLowerThanStart() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        ResponseEntity<String> response = restTemplate.exchange("/api/v1/shifts", HttpMethod.POST,
                new HttpEntity<>(shiftBody(ctx, start, start.plusSeconds(3600), 100, 50, UUID.randomUUID()), ctx.headers()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("ODOMETER_REGRESSION");
    }

    @Test
    void rejectsAShiftLongerThanTwentyHours() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        ResponseEntity<String> response = restTemplate.exchange("/api/v1/shifts", HttpMethod.POST,
                new HttpEntity<>(shiftBody(ctx, start, start.plus(21, ChronoUnit.HOURS), 0, 10, UUID.randomUUID()), ctx.headers()),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("VALIDATION_ERROR");
    }

    @Test
    void rejectsAnOverlappingOdometerRangeOnTheSameVehicle() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        ResponseEntity<Map> first = postShift(ctx, shiftBody(ctx, start, start.plusSeconds(3600), 0, 100, UUID.randomUUID()));
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> overlapping = restTemplate.exchange("/api/v1/shifts", HttpMethod.POST,
                new HttpEntity<>(shiftBody(ctx, start.plusSeconds(7200), start.plusSeconds(10800), 50, 150, UUID.randomUUID()), ctx.headers()),
                String.class);
        assertThat(overlapping.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(overlapping.getBody()).contains("ODOMETER_OVERLAP");
    }

    @Test
    void backToBackOdometerRangesAreNotConsideredOverlapping() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        ResponseEntity<Map> first = postShift(ctx, shiftBody(ctx, start, start.plusSeconds(3600), 0, 100, UUID.randomUUID()));
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<Map> backToBack = postShift(ctx,
                shiftBody(ctx, start.plusSeconds(7200), start.plusSeconds(10800), 100, 150, UUID.randomUUID()));
        assertThat(backToBack.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void sameClientUuidTwiceIsIdempotent() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        UUID clientUuid = UUID.randomUUID();
        Map<String, Object> body = shiftBody(ctx, start, start.plusSeconds(3600), 0, 50, clientUuid);

        ResponseEntity<Map> first = postShift(ctx, body);
        ResponseEntity<Map> second = postShift(ctx, body);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getBody().get("id")).isEqualTo(first.getBody().get("id"));
    }

    @Test
    void supersedeReplacesTheShiftAndDeleteSoftDeletesIt() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        Map<String, Object> created = postShift(ctx, shiftBody(ctx, start, start.plusSeconds(3600), 0, 50, UUID.randomUUID())).getBody();
        String shiftId = (String) created.get("id");

        Map<String, Object> patchBody = shiftBody(ctx, start, start.plusSeconds(3600), 0, 60, UUID.randomUUID());
        ResponseEntity<Map> patched = restTemplate.exchange(
                "/api/v1/shifts/" + shiftId, HttpMethod.PATCH, new HttpEntity<>(patchBody, ctx.headers()), Map.class);
        assertThat(patched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(patched.getBody().get("id")).isNotEqualTo(shiftId);

        ResponseEntity<Map> listAfterPatch = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        List<Map<String, Object>> items = (List<Map<String, Object>>) listAfterPatch.getBody().get("items");
        assertThat(items).hasSize(1);
        assertThat(items.get(0).get("id")).isEqualTo(patched.getBody().get("id"));

        String newShiftId = (String) patched.getBody().get("id");
        ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                "/api/v1/shifts/" + newShiftId, HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<Map> listAfterDelete = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat((List) listAfterDelete.getBody().get("items")).isEmpty();
    }

    @Test
    void cannotSupersedeAnAlreadySupersededShift() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.now();
        Map<String, Object> created = postShift(ctx, shiftBody(ctx, start, start.plusSeconds(3600), 0, 50, UUID.randomUUID())).getBody();
        String shiftId = (String) created.get("id");

        restTemplate.exchange("/api/v1/shifts/" + shiftId, HttpMethod.PATCH,
                new HttpEntity<>(shiftBody(ctx, start, start.plusSeconds(3600), 0, 60, UUID.randomUUID()), ctx.headers()), Map.class);

        ResponseEntity<String> secondPatch = restTemplate.exchange("/api/v1/shifts/" + shiftId, HttpMethod.PATCH,
                new HttpEntity<>(shiftBody(ctx, start, start.plusSeconds(3600), 0, 70, UUID.randomUUID()), ctx.headers()), String.class);
        assertThat(secondPatch.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void cannotCreateAShiftAgainstAnotherRidersVehicleOrPlatform() {
        RiderContext ctxA = setUpRider();
        RiderContext ctxB = setUpRider();
        Instant start = Instant.now();

        Map<String, Object> bodyWithBsVehicle = new java.util.HashMap<>(shiftBody(ctxA, start, start.plusSeconds(3600), 0, 50, UUID.randomUUID()));
        bodyWithBsVehicle.put("vehicleId", ctxB.vehicleId());

        ResponseEntity<String> response = restTemplate.exchange("/api/v1/shifts", HttpMethod.POST,
                new HttpEntity<>(bodyWithBsVehicle, ctxA.headers()), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void riderCannotSupersedeOrDeleteAnotherRidersShiftByGuessingItsId() {
        RiderContext ctxB = setUpRider();
        Instant start = Instant.now();
        Map<String, Object> shiftB = postShift(ctxB, shiftBody(ctxB, start, start.plusSeconds(3600), 0, 50, UUID.randomUUID())).getBody();
        String shiftId = (String) shiftB.get("id");

        RiderContext ctxA = setUpRider();

        ResponseEntity<String> patchAttempt = restTemplate.exchange("/api/v1/shifts/" + shiftId, HttpMethod.PATCH,
                new HttpEntity<>(shiftBody(ctxA, start, start.plusSeconds(3600), 0, 60, UUID.randomUUID()), ctxA.headers()), String.class);
        assertThat(patchAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> deleteAttempt = restTemplate.exchange("/api/v1/shifts/" + shiftId, HttpMethod.DELETE,
                new HttpEntity<>(ctxA.headers()), String.class);
        assertThat(deleteAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
