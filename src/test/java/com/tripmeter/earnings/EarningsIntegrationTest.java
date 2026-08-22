package com.tripmeter.earnings;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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

class EarningsIntegrationTest extends AbstractIntegrationTest {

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

    private void createShift(RiderContext ctx, Instant start, Instant end, double gross, double tips, double startOdo, double endOdo, int orders) {
        Map<String, Object> body = Map.of(
                "vehicleId", ctx.vehicleId(),
                "platformId", ctx.platformId(),
                "startedAt", start.toString(),
                "endedAt", end.toString(),
                "grossEarnings", gross,
                "tips", tips,
                "ordersCount", orders,
                "startOdometer", startOdo,
                "endOdometer", endOdo,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private void createRecurringExpense(RiderContext ctx, double amount, LocalDate startDate) {
        Map<String, Object> body = Map.of(
                "category", "INSURANCE", "amount", amount, "period", "MONTHLY", "startDate", startDate.toString());
        restTemplate.exchange("/api/v1/recurring-expenses", HttpMethod.POST, new HttpEntity<>(body, ctx.headers()), Map.class);
    }

    @Test
    void dailySummaryCombinesShiftsFixedAllocationAndMaintenanceDefault() {
        RiderContext ctx = setUpRider();
        createRecurringExpense(ctx, 3000.0, LocalDate.of(2026, 1, 1));

        Instant shiftStart = Instant.parse("2026-05-10T04:00:00Z");
        createShift(ctx, shiftStart, shiftStart.plusSeconds(7200), 1000.0, 100.0, 0.0, 40.0, 12);

        ResponseEntity<List> daily = restTemplate.exchange(
                "/api/v1/earnings/daily?date=2026-05-10", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(daily.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(daily.getBody()).hasSize(1);
        Map<String, Object> summary = (Map<String, Object>) daily.getBody().get(0);

        assertThat(new BigDecimal(summary.get("gross").toString())).isEqualByComparingTo("1000.00");
        assertThat(new BigDecimal(summary.get("tips").toString())).isEqualByComparingTo("100.00");
        assertThat(new BigDecimal(summary.get("distanceKm").toString())).isEqualByComparingTo("40.00");
        assertThat(summary.get("ordersCount")).isEqualTo(12);
        // No fuel entries logged -> fuelCostPerKm is null/0; maintenance defaults to 0.60/km (petrol, below floor)
        // variableCost = 40 * 0.60 = 24.00; fixedCostAllocated = 3000/1 workingDay = 3000.00
        assertThat(new BigDecimal(summary.get("variableCost").toString())).isEqualByComparingTo("24.00");
        assertThat(new BigDecimal(summary.get("fixedCostAllocated").toString())).isEqualByComparingTo("3000.00");
        // net = 1000 + 100 - 24 - 3000 = -1924.00
        assertThat(new BigDecimal(summary.get("net").toString())).isEqualByComparingTo("-1924.00");
    }

    @Test
    void addingASecondShiftOnADifferentDayChangesTheWeekToDateRollup() {
        RiderContext ctx = setUpRider();
        createRecurringExpense(ctx, 700.0, LocalDate.of(2026, 1, 1));

        Instant monday = Instant.parse("2026-06-01T04:00:00Z"); // a Monday
        createShift(ctx, monday, monday.plusSeconds(7200), 800.0, 0.0, 0.0, 40.0, 10);

        ResponseEntity<Map> rangeBefore = restTemplate.exchange(
                "/api/v1/earnings/range?from=2026-06-01&to=2026-06-07", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(rangeBefore.getBody().get("daysWorked")).isEqualTo(1);
        BigDecimal netBefore = new BigDecimal(rangeBefore.getBody().get("net").toString());

        Instant tuesday = monday.plusSeconds(86400);
        createShift(ctx, tuesday, tuesday.plusSeconds(7200), 800.0, 0.0, 40.0, 80.0, 10);

        ResponseEntity<Map> rangeAfter = restTemplate.exchange(
                "/api/v1/earnings/range?from=2026-06-01&to=2026-06-07", HttpMethod.GET,
                new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(rangeAfter.getBody().get("daysWorked")).isEqualTo(2);
        BigDecimal netAfter = new BigDecimal(rangeAfter.getBody().get("net").toString());

        assertThat(netAfter).isNotEqualByComparingTo(netBefore);
        assertThat(new BigDecimal(rangeAfter.getBody().get("gross").toString())).isEqualByComparingTo("1600.00");
    }

    @Test
    void aDateWithNoShiftsReturnsAnEmptyDailyList() {
        RiderContext ctx = setUpRider();
        ResponseEntity<List> daily = restTemplate.exchange(
                "/api/v1/earnings/daily?date=2026-01-01", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(daily.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(daily.getBody()).isEmpty();
    }

    @Test
    void malformedDateIsRejectedWithValidationError() {
        RiderContext ctx = setUpRider();
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/earnings/daily?date=not-a-date", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code")).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void dashboardReturnsAllThreeRollups() {
        RiderContext ctx = setUpRider();
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/earnings/dashboard", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKeys("today", "weekToDate", "monthToDate");
    }
}
