package com.tripmeter.sync;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.time.Instant;
import java.util.ArrayList;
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

class SyncIntegrationTest extends AbstractIntegrationTest {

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

    private ResponseEntity<Map> postBatch(RiderContext ctx, List<Map<String, Object>> operations) {
        return restTemplate.exchange(
                "/api/v1/sync/batch", HttpMethod.POST,
                new HttpEntity<>(Map.of("operations", operations), ctx.headers()), Map.class);
    }

    private Map<String, Object> op(String type, Map<String, Object> payload) {
        return Map.of("clientOperationId", UUID.randomUUID().toString(), "type", type, "payload", payload);
    }

    @Test
    void aMixedBatchAppliesEachOperationIndependently() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.parse("2026-03-10T04:00:00Z");

        Map<String, Object> validShift = Map.of(
                "vehicleId", ctx.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", start.toString(), "endedAt", start.plusSeconds(3600).toString(),
                "grossEarnings", 500.0, "startOdometer", 0.0, "endOdometer", 20.0,
                "clientUuid", UUID.randomUUID().toString());

        // Invalid: endOdometer < startOdometer -> the shift's own validation rejects it
        Map<String, Object> invalidShift = Map.of(
                "vehicleId", ctx.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", start.toString(), "endedAt", start.plusSeconds(3600).toString(),
                "grossEarnings", 500.0, "startOdometer", 100.0, "endOdometer", 10.0,
                "clientUuid", UUID.randomUUID().toString());

        Map<String, Object> validExpense = Map.of(
                "category", "PARKING", "amount", 50.0, "incurredAt", Instant.now().toString(),
                "clientUuid", UUID.randomUUID().toString());

        List<Map<String, Object>> operations = new ArrayList<>();
        operations.add(op("SHIFT_CREATE", validShift));
        operations.add(op("SHIFT_CREATE", invalidShift));
        operations.add(op("EXPENSE_CREATE", validExpense));

        ResponseEntity<Map> response = postBatch(ctx, operations);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, Object>> results = (List<Map<String, Object>>) response.getBody().get("results");
        assertThat(results).hasSize(3);
        assertThat(results.get(0).get("status")).isEqualTo("APPLIED");
        assertThat(results.get(0).get("resultId")).isNotNull();
        assertThat(results.get(1).get("status")).isEqualTo("FAILED");
        assertThat(results.get(1).get("errorCode")).isEqualTo("ODOMETER_REGRESSION");
        assertThat(results.get(2).get("status")).isEqualTo("APPLIED");

        // The valid shift really landed - proven independently of the failed one, not rolled back with it
        ResponseEntity<Map> shifts = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(((List<?>) shifts.getBody().get("items"))).hasSize(1);
    }

    @Test
    void resubmittingTheSameBatchIsIdempotent() {
        RiderContext ctx = setUpRider();
        Instant start = Instant.parse("2026-03-11T04:00:00Z");
        UUID clientUuid = UUID.randomUUID();

        Map<String, Object> shift = Map.of(
                "vehicleId", ctx.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", start.toString(), "endedAt", start.plusSeconds(3600).toString(),
                "grossEarnings", 500.0, "startOdometer", 0.0, "endOdometer", 20.0,
                "clientUuid", clientUuid.toString());

        List<Map<String, Object>> operations = List.of(op("SHIFT_CREATE", shift));

        ResponseEntity<Map> first = postBatch(ctx, operations);
        List<Map<String, Object>> firstResults = (List<Map<String, Object>>) first.getBody().get("results");
        Object firstId = firstResults.get(0).get("resultId");
        assertThat(firstResults.get(0).get("status")).isEqualTo("APPLIED");

        ResponseEntity<Map> retry = postBatch(ctx, operations);
        List<Map<String, Object>> retryResults = (List<Map<String, Object>>) retry.getBody().get("results");
        assertThat(retryResults.get(0).get("status")).isEqualTo("APPLIED");
        assertThat(retryResults.get(0).get("resultId")).isEqualTo(firstId);
    }

    @Test
    void malformedPayloadFailsOnlyThatOperationNotTheWholeBatch() {
        RiderContext ctx = setUpRider();

        Map<String, Object> malformed = Map.of("category", "NOT_A_REAL_CATEGORY", "amount", "not-a-number");
        Map<String, Object> validExpense = Map.of(
                "category", "FINE", "amount", 100.0, "incurredAt", Instant.now().toString(),
                "clientUuid", UUID.randomUUID().toString());

        List<Map<String, Object>> operations = List.of(op("EXPENSE_CREATE", malformed), op("EXPENSE_CREATE", validExpense));

        ResponseEntity<Map> response = postBatch(ctx, operations);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, Object>> results = (List<Map<String, Object>>) response.getBody().get("results");
        assertThat(results.get(0).get("status")).isEqualTo("FAILED");
        assertThat(results.get(1).get("status")).isEqualTo("APPLIED");
    }

    @Test
    void aBatchOverTheSizeLimitIsRejectedEntirely() {
        RiderContext ctx = setUpRider();
        List<Map<String, Object>> operations = new ArrayList<>();
        for (int i = 0; i < 201; i++) {
            operations.add(op("EXPENSE_CREATE", Map.of(
                    "category", "OTHER", "amount", 1.0, "incurredAt", Instant.now().toString(),
                    "clientUuid", UUID.randomUUID().toString())));
        }

        ResponseEntity<Map> response = postBatch(ctx, operations);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().get("code")).isEqualTo("BATCH_TOO_LARGE");
    }

    @Test
    void crossTenantVehicleReferenceFailsThatOperationWithNotFound() {
        RiderContext ctx = setUpRider();
        RiderContext otherRider = setUpRider();
        Instant start = Instant.parse("2026-03-12T04:00:00Z");

        Map<String, Object> shiftAgainstOthersVehicle = Map.of(
                "vehicleId", otherRider.vehicleId(), "platformId", ctx.platformId(),
                "startedAt", start.toString(), "endedAt", start.plusSeconds(3600).toString(),
                "grossEarnings", 500.0, "startOdometer", 0.0, "endOdometer", 20.0,
                "clientUuid", UUID.randomUUID().toString());

        ResponseEntity<Map> response = postBatch(ctx, List.of(op("SHIFT_CREATE", shiftAgainstOthersVehicle)));
        List<Map<String, Object>> results = (List<Map<String, Object>>) response.getBody().get("results");
        assertThat(results.get(0).get("status")).isEqualTo("FAILED");
        assertThat(results.get(0).get("errorCode")).isEqualTo("NOT_FOUND");
    }
}
