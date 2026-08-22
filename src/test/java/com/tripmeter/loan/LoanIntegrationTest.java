package com.tripmeter.loan;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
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
import org.springframework.jdbc.core.JdbcTemplate;

class LoanIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private HttpHeaders registerAndAuthHeaders() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map body = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) body.get("accessToken"));
        return headers;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> createLoan(HttpHeaders headers) {
        Map<String, Object> body = Map.of(
                "lenderName", "HDFC Bank",
                "accountNumber", "1234567890123456",
                "principal", 87450,
                "annualInterestRate", 11.75,
                "tenureMonths", 29,
                "firstEmiDate", "2026-01-05");
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/loans", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    @Test
    void createGeneratesTheFullScheduleClosingAtExactlyZero() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> loan = createLoan(headers);
        String loanId = (String) loan.get("id");
        assertThat(loan.get("accountNumberMasked")).asString().doesNotContain("1234567890123456");
        assertThat(loan.get("emiAmount")).isNotNull();

        ResponseEntity<Map> scheduleResponse = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/schedule?page=0&size=50", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(scheduleResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> content = (List<Map<String, Object>>) scheduleResponse.getBody().get("content");
        assertThat(content).hasSize(29);
        Map<String, Object> lastInstallment = content.get(28);
        assertThat(lastInstallment.get("installmentNo")).isEqualTo(29);
        assertThat(new java.math.BigDecimal(lastInstallment.get("outstandingAfter").toString()))
                .isEqualByComparingTo(java.math.BigDecimal.ZERO);
    }

    @Test
    void summaryReflectsAnUnpaidLoanCorrectly() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> loan = createLoan(headers);
        String loanId = (String) loan.get("id");

        ResponseEntity<Map> summary = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/summary", HttpMethod.GET, new HttpEntity<>(headers), Map.class);

        assertThat(summary.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summary.getBody().get("installmentsRemaining")).isEqualTo(29);
        assertThat(new java.math.BigDecimal(summary.getBody().get("outstandingPrincipal").toString()))
                .isEqualByComparingTo("87450.00");
        assertThat(new java.math.BigDecimal(summary.getBody().get("percentRepaid").toString()))
                .isEqualByComparingTo(java.math.BigDecimal.ZERO);
    }

    @Test
    void payingAnInstallmentUpdatesTheScheduleAndCreatesAMatchingEmiExpense() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> loan = createLoan(headers);
        String loanId = (String) loan.get("id");

        Integer expensesBefore = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM expense WHERE category = 'EMI'", Integer.class);

        ResponseEntity<Map> payResponse = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/payments/1/pay", HttpMethod.POST, new HttpEntity<>(headers), Map.class);
        assertThat(payResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(payResponse.getBody().get("status")).isEqualTo("PAID");

        Integer expensesAfter = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM expense WHERE category = 'EMI'", Integer.class);
        assertThat(expensesAfter).isEqualTo(expensesBefore + 1);

        ResponseEntity<Map> summaryAfterPay = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/summary", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(summaryAfterPay.getBody().get("installmentsRemaining")).isEqualTo(28);

        // Paying the same installment twice is rejected.
        ResponseEntity<String> secondPay = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/payments/1/pay", HttpMethod.POST, new HttpEntity<>(headers), String.class);
        assertThat(secondPay.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void prepaymentSimulationReducesTenureAndSavesInterestWithoutMutatingTheRealSchedule() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> loan = createLoan(headers);
        String loanId = (String) loan.get("id");

        Map<String, Object> body = Map.of("month", 8, "amount", 20000);
        ResponseEntity<Map> simResponse = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/simulate-prepayment", HttpMethod.POST,
                new HttpEntity<>(body, headers), Map.class);

        assertThat(simResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(simResponse.getBody().get("originalTenureMonths")).isEqualTo(29);
        int revisedTenure = (int) simResponse.getBody().get("revisedTenureMonths");
        assertThat(revisedTenure).isLessThan(29);
        assertThat(new java.math.BigDecimal(simResponse.getBody().get("interestSaved").toString()))
                .isGreaterThan(java.math.BigDecimal.ZERO);

        // The real schedule is untouched - still 29 rows, nothing paid.
        ResponseEntity<Map> summaryAfterSimulation = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/summary", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(summaryAfterSimulation.getBody().get("installmentsRemaining")).isEqualTo(29);
    }

    @Test
    void riderCannotAccessOrPayAnotherRidersLoanByGuessingItsId() {
        HttpHeaders headersB = registerAndAuthHeaders();
        Map<String, Object> loanB = createLoan(headersB);
        String loanId = (String) loanB.get("id");

        HttpHeaders headersA = registerAndAuthHeaders();

        assertThat(restTemplate.exchange("/api/v1/loans/" + loanId + "/summary", HttpMethod.GET,
                new HttpEntity<>(headersA), String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange("/api/v1/loans/" + loanId + "/payments/1/pay", HttpMethod.POST,
                new HttpEntity<>(headersA), String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
