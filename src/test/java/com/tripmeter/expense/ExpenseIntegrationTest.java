package com.tripmeter.expense;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.time.Instant;
import java.util.HashMap;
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

class ExpenseIntegrationTest extends AbstractIntegrationTest {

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

    private ResponseEntity<Map> createExpense(RiderContext ctx, String category, double amount, UUID clientUuid) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "category", category,
                "amount", amount,
                "incurredAt", Instant.now().toString(),
                "clientUuid", clientUuid.toString()));
        return restTemplate.exchange("/api/v1/expenses", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
    }

    private void createShift(RiderContext ctx, Instant start, double startOdo, double endOdo) {
        Map<String, Object> body = Map.of(
                "vehicleId", ctx.vehicleId(),
                "platformId", ctx.platformId(),
                "startedAt", start.toString(),
                "endedAt", start.plusSeconds(7200).toString(),
                "grossEarnings", 500.0,
                "startOdometer", startOdo,
                "endOdometer", endOdo,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void createIsIdempotentOnClientUuidAndListSupportsFiltering() {
        RiderContext ctx = setUpRider();
        UUID clientUuid = UUID.randomUUID();

        ResponseEntity<Map> first = createExpense(ctx, "TYRE", 1500.0, clientUuid);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String expenseId = (String) first.getBody().get("id");

        ResponseEntity<Map> retry = createExpense(ctx, "TYRE", 1500.0, clientUuid);
        assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(retry.getBody().get("id")).isEqualTo(expenseId);

        createExpense(ctx, "FINE", 200.0, UUID.randomUUID());

        ResponseEntity<List> tyreOnly = restTemplate.exchange(
                "/api/v1/expenses?category=TYRE", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(tyreOnly.getBody()).hasSize(1);

        ResponseEntity<List> all = restTemplate.exchange(
                "/api/v1/expenses", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(all.getBody()).hasSize(2);
    }

    @Test
    void deleteRemovesTheExpenseAndCrossTenantDeleteIs404() {
        RiderContext ctx = setUpRider();
        RiderContext otherRider = setUpRider();
        ResponseEntity<Map> created = createExpense(ctx, "PARKING", 50.0, UUID.randomUUID());
        String expenseId = (String) created.getBody().get("id");

        ResponseEntity<Void> crossTenant = restTemplate.exchange(
                "/api/v1/expenses/" + expenseId, HttpMethod.DELETE, new HttpEntity<>(otherRider.headers()), Void.class);
        assertThat(crossTenant.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<Void> delete = restTemplate.exchange(
                "/api/v1/expenses/" + expenseId, HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);
        assertThat(delete.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<List> afterDelete = restTemplate.exchange(
                "/api/v1/expenses", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(afterDelete.getBody()).isEmpty();
    }

    @Test
    void recurringExpenseCreateListAndDeactivate() {
        RiderContext ctx = setUpRider();
        Map<String, Object> body = Map.of(
                "category", "INSURANCE",
                "amount", 1200.0,
                "period", "MONTHLY",
                "startDate", "2026-01-01");
        ResponseEntity<Map> created = restTemplate.exchange(
                "/api/v1/recurring-expenses", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String recurringId = (String) created.getBody().get("id");

        ResponseEntity<List> active = restTemplate.exchange(
                "/api/v1/recurring-expenses", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(active.getBody()).hasSize(1);

        ResponseEntity<Map> deactivated = restTemplate.exchange(
                "/api/v1/recurring-expenses/" + recurringId + "/deactivate", HttpMethod.POST,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(deactivated.getBody().get("active")).isEqualTo(false);

        ResponseEntity<List> activeAfter = restTemplate.exchange(
                "/api/v1/recurring-expenses", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(activeAfter.getBody()).isEmpty();

        ResponseEntity<List> includingInactive = restTemplate.exchange(
                "/api/v1/recurring-expenses?includeInactive=true", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(includingInactive.getBody()).hasSize(1);
    }

    @Test
    void addingAShiftToAMonthVisiblyChangesThatMonthsPerDayFixedAllocation() {
        RiderContext ctx = setUpRider();
        Map<String, Object> recurringBody = Map.of(
                "category", "INSURANCE",
                "amount", 3000.0,
                "period", "MONTHLY",
                "startDate", "2026-01-01");
        restTemplate.exchange("/api/v1/recurring-expenses", HttpMethod.POST,
                new HttpEntity<>(recurringBody, ctx.headers()), Map.class);

        Instant marchStart = Instant.parse("2026-03-10T04:00:00Z");
        ResponseEntity<Map> beforeShift = restTemplate.exchange(
                "/api/v1/expenses/fixed-cost-allocation?yearMonth=2026-03", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(beforeShift.getBody().get("workingDays")).isEqualTo(0);
        Object perDayBefore = beforeShift.getBody().get("perDayAllocation");
        assertThat(new java.math.BigDecimal(perDayBefore.toString())).isEqualByComparingTo("3000.00");

        createShift(ctx, marchStart, 0.0, 40.0);

        ResponseEntity<Map> afterShift = restTemplate.exchange(
                "/api/v1/expenses/fixed-cost-allocation?yearMonth=2026-03", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(afterShift.getBody().get("workingDays")).isEqualTo(1);
        Object perDayAfter = afterShift.getBody().get("perDayAllocation");
        assertThat(new java.math.BigDecimal(perDayAfter.toString())).isEqualByComparingTo("3000.00");

        // The divisor changed (0 -> clamped 1 -> real 1, same result here) - prove the
        // visible change with a second shift on a different day, which halves it.
        createShift(ctx, marchStart.plusSeconds(86400), 40.0, 80.0);

        ResponseEntity<Map> afterSecondShift = restTemplate.exchange(
                "/api/v1/expenses/fixed-cost-allocation?yearMonth=2026-03", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(afterSecondShift.getBody().get("workingDays")).isEqualTo(2);
        Object perDayAfterSecond = afterSecondShift.getBody().get("perDayAllocation");
        assertThat(new java.math.BigDecimal(perDayAfterSecond.toString())).isEqualByComparingTo("1500.00");
        assertThat(new java.math.BigDecimal(perDayAfterSecond.toString()))
                .isNotEqualByComparingTo(new java.math.BigDecimal(perDayAfter.toString()));
    }

    @Test
    void maintenanceRateEndpointFallsBackToDefaultBelowReliabilityFloor() {
        RiderContext ctx = setUpRider();
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.vehicleId() + "/maintenance-rate", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("estimated")).isEqualTo(true);
        assertThat(new java.math.BigDecimal(response.getBody().get("ratePerKm").toString()))
                .isEqualByComparingTo("0.60");
    }

    @Test
    void crossTenantCannotReadAnotherRidersMaintenanceRateByGuessingTheVehicleId() {
        RiderContext ctx = setUpRider();
        RiderContext otherRider = setUpRider();

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/vehicles/" + ctx.vehicleId() + "/maintenance-rate", HttpMethod.GET,
                new HttpEntity<>(otherRider.headers()), Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
