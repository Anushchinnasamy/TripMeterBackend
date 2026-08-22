package com.tripmeter.rider;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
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

class RiderProfileIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private record Rider(String accessToken, String password) {
    }

    private Rider registerRider() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        String password = "correct-horse-battery";
        Map<String, String> body = restTemplate.postForEntity(
                "/api/v1/auth/register",
                Map.of("email", email, "password", password, "displayName", "Test Rider"),
                Map.class).getBody();
        return new Rider((String) body.get("accessToken"), password);
    }

    private HttpHeaders authHeaders(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return headers;
    }

    @Test
    void profileRoundTripsAndMasksIndianFormatsCorrectly() {
        Rider rider = registerRider();
        HttpHeaders headers = authHeaders(rider.accessToken());

        Map<String, Object> update = Map.of(
                "fullName", "Karthik Subramaniam",
                "recoveryPhone", "9876543210",
                "city", "Chennai",
                "state", "Tamil Nadu",
                "pincode", "600001",
                "licenceNumber", "TN142019SOMELIC5678",
                "bloodGroup", "O+",
                "preferredLanguage", "ta");

        ResponseEntity<Map> updateResponse = restTemplate.exchange(
                "/api/v1/me", HttpMethod.PUT, new HttpEntity<>(update, headers), Map.class);
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResponse.getBody().get("recoveryPhoneMasked")).isEqualTo("••••••3210");
        assertThat(updateResponse.getBody().get("licenceNumberMasked")).isEqualTo("TN14 ****5678");
        assertThat(updateResponse.getBody().get("recoveryPhoneVerified")).isEqualTo(false);

        ResponseEntity<Map> getResponse = restTemplate.exchange(
                "/api/v1/me", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(getResponse.getBody().get("fullName")).isEqualTo("Karthik Subramaniam");
        assertThat(getResponse.getBody().get("recoveryPhoneMasked")).isEqualTo("••••••3210");
        assertThat(getResponse.getBody().get("preferredLanguage")).isEqualTo("ta");
        // Raw values never appear anywhere in the response.
        assertThat(getResponse.getBody().toString()).doesNotContain("9876543210");
        assertThat(getResponse.getBody().toString()).doesNotContain("TN142019SOMELIC5678");
    }

    @Test
    void revealRefusesWithoutStepUpAndWorksAfterIt() {
        Rider rider = registerRider();
        HttpHeaders headers = authHeaders(rider.accessToken());

        restTemplate.exchange("/api/v1/me", HttpMethod.PUT,
                new HttpEntity<>(Map.of("recoveryPhone", "9876543210"), headers), Map.class);

        ResponseEntity<String> withoutStepUp = restTemplate.exchange(
                "/api/v1/me/reveal", HttpMethod.POST,
                new HttpEntity<>(Map.of("field", "RECOVERY_PHONE"), headers), String.class);
        assertThat(withoutStepUp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(withoutStepUp.getBody()).contains("STEP_UP_REQUIRED");

        ResponseEntity<Map> verify = restTemplate.exchange(
                "/api/v1/auth/verify-password", HttpMethod.POST,
                new HttpEntity<>(Map.of("password", rider.password()), headers), Map.class);
        assertThat(verify.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> withStepUp = restTemplate.exchange(
                "/api/v1/me/reveal", HttpMethod.POST,
                new HttpEntity<>(Map.of("field", "RECOVERY_PHONE"), headers), Map.class);
        assertThat(withStepUp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(withStepUp.getBody().get("value")).isEqualTo("9876543210");
    }

    @Test
    void revealWritesAnAuditRow() {
        Rider rider = registerRider();
        HttpHeaders headers = authHeaders(rider.accessToken());
        restTemplate.exchange("/api/v1/me", HttpMethod.PUT,
                new HttpEntity<>(Map.of("recoveryPhone", "9876543210"), headers), Map.class);
        restTemplate.exchange("/api/v1/auth/verify-password", HttpMethod.POST,
                new HttpEntity<>(Map.of("password", rider.password()), headers), Map.class);

        Integer before = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM sensitive_access_audit", Integer.class);
        ResponseEntity<Map> reveal = restTemplate.exchange(
                "/api/v1/me/reveal", HttpMethod.POST,
                new HttpEntity<>(Map.of("field", "RECOVERY_PHONE"), headers), Map.class);
        assertThat(reveal.getStatusCode()).isEqualTo(HttpStatus.OK);
        Integer after = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM sensitive_access_audit", Integer.class);
        assertThat(after).isEqualTo(before + 1);
    }

    @Test
    void emergencyContactCrudEnforcesMaxThreeAndExactlyOnePrimary() {
        Rider rider = registerRider();
        HttpHeaders headers = authHeaders(rider.accessToken());

        Map<String, Object> first = create(headers, "Contact One", "SPOUSE", "9876543210");
        assertThat(first.get("primary")).isEqualTo(true);

        Map<String, Object> second = create(headers, "Contact Two", "PARENT", "9123456780");
        assertThat(second.get("primary")).isEqualTo(false);

        create(headers, "Contact Three", "SIBLING", "9988776655");

        ResponseEntity<String> fourth = restTemplate.exchange(
                "/api/v1/me/emergency-contacts", HttpMethod.POST,
                new HttpEntity<>(Map.of("name", "Contact Four", "relation", "FRIEND", "phone", "9000000000"), headers),
                String.class);
        assertThat(fourth.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(fourth.getBody()).contains("LIMIT_EXCEEDED");

        String secondId = (String) second.get("id");
        ResponseEntity<Map> promoted = restTemplate.exchange(
                "/api/v1/me/emergency-contacts/" + secondId + "/make-primary", HttpMethod.POST,
                new HttpEntity<>(headers), Map.class);
        assertThat(promoted.getBody().get("primary")).isEqualTo(true);

        ResponseEntity<java.util.List> list = restTemplate.exchange(
                "/api/v1/me/emergency-contacts", HttpMethod.GET, new HttpEntity<>(headers), java.util.List.class);
        long primaryCount = list.getBody().stream()
                .filter(c -> Boolean.TRUE.equals(((Map<?, ?>) c).get("primary")))
                .count();
        assertThat(primaryCount).isEqualTo(1);
    }

    @Test
    void riderCannotModifyAnotherRidersEmergencyContactByGuessingItsId() {
        Rider riderA = registerRider();
        Rider riderB = registerRider();

        Map<String, Object> ridersBContact = create(authHeaders(riderB.accessToken()), "B's Contact", "SPOUSE", "9876543210");
        String contactId = (String) ridersBContact.get("id");

        HttpHeaders headersA = authHeaders(riderA.accessToken());

        ResponseEntity<String> updateAttempt = restTemplate.exchange(
                "/api/v1/me/emergency-contacts/" + contactId, HttpMethod.PUT,
                new HttpEntity<>(Map.of("name", "Hijacked", "relation", "OTHER", "phone", "9000000001"), headersA),
                String.class);
        assertThat(updateAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> deleteAttempt = restTemplate.exchange(
                "/api/v1/me/emergency-contacts/" + contactId, HttpMethod.DELETE,
                new HttpEntity<>(headersA), String.class);
        assertThat(deleteAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> promoteAttempt = restTemplate.exchange(
                "/api/v1/me/emergency-contacts/" + contactId + "/make-primary", HttpMethod.POST,
                new HttpEntity<>(headersA), String.class);
        assertThat(promoteAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // Rider B still owns their own untouched contact.
        ResponseEntity<java.util.List> listB = restTemplate.exchange(
                "/api/v1/me/emergency-contacts", HttpMethod.GET,
                new HttpEntity<>(authHeaders(riderB.accessToken())), java.util.List.class);
        assertThat(listB.getBody()).hasSize(1);
        assertThat(((Map<?, ?>) listB.getBody().get(0)).get("name")).isEqualTo("B's Contact");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> create(HttpHeaders headers, String name, String relation, String phone) {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/me/emergency-contacts", HttpMethod.POST,
                new HttpEntity<>(Map.of("name", name, "relation", relation, "phone", phone), headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }
}
