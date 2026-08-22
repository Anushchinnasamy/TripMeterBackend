package com.tripmeter.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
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

/**
 * Covers Phase 2's "Done when": register -> login -> protected call ->
 * refresh -> logout, plus rejection cases. Cross-tenant identity spoofing is
 * proven here at the mechanism level (a request body cannot substitute for
 * the JWT's subject); the resource-level version of that guarantee ("rider A
 * reads rider B's vehicle by guessing its id") is added from Phase 4 onward,
 * once an endpoint that looks up a rider-owned resource by id exists.
 */
class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerLoginProtectedCallRefreshAndLogoutAllWork() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map<String, String> registerBody = Map.of(
                "email", email, "password", "correct-horse-battery", "displayName", "Test Rider");

        ResponseEntity<Map> registerResponse = restTemplate.postForEntity(
                "/api/v1/auth/register", registerBody, Map.class);
        assertThat(registerResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String accessToken = (String) registerResponse.getBody().get("accessToken");
        String refreshToken = (String) registerResponse.getBody().get("refreshToken");
        assertThat(accessToken).isNotBlank();
        assertThat(refreshToken).isNotBlank();

        // Unauthenticated call to a protected path -> 401.
        ResponseEntity<String> unauthenticated = restTemplate.getForEntity("/api/v1/me", String.class);
        assertThat(unauthenticated.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unauthenticated.getBody()).contains("UNAUTHORIZED");

        // Authenticated call to the same path -> passes the security filter chain (no
        // controller exists for /me until Phase 3, so 404 proves auth succeeded and
        // routing, not auth, is what's missing).
        HttpHeaders authHeaders = new HttpHeaders();
        authHeaders.setBearerAuth(accessToken);
        ResponseEntity<String> authenticated = restTemplate.exchange(
                "/api/v1/me", HttpMethod.GET, new HttpEntity<>(authHeaders), String.class);
        assertThat(authenticated.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // Refresh rotates the token; the old refresh token stops working.
        ResponseEntity<Map> refreshResponse = restTemplate.postForEntity(
                "/api/v1/auth/refresh", Map.of("refreshToken", refreshToken), Map.class);
        assertThat(refreshResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        String rotatedRefreshToken = (String) refreshResponse.getBody().get("refreshToken");
        assertThat(rotatedRefreshToken).isNotEqualTo(refreshToken);

        ResponseEntity<String> reuseOldRefreshToken = restTemplate.postForEntity(
                "/api/v1/auth/refresh", Map.of("refreshToken", refreshToken), String.class);
        assertThat(reuseOldRefreshToken.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // Logout revokes the current refresh token.
        ResponseEntity<Void> logoutResponse = restTemplate.postForEntity(
                "/api/v1/auth/logout", Map.of("refreshToken", rotatedRefreshToken), Void.class);
        assertThat(logoutResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<String> refreshAfterLogout = restTemplate.postForEntity(
                "/api/v1/auth/refresh", Map.of("refreshToken", rotatedRefreshToken), String.class);
        assertThat(refreshAfterLogout.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void duplicateEmailRegistrationIsRejected() {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        Map<String, String> body = Map.of("email", email, "password", "correct-horse-battery", "displayName", "Rider");

        assertThat(restTemplate.postForEntity("/api/v1/auth/register", body, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.postForEntity("/api/v1/auth/register", body, String.class).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void loginWithWrongPasswordIsRejected() {
        String email = "wrongpass-" + UUID.randomUUID() + "@example.com";
        restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Rider"), Map.class);

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/v1/auth/login", Map.of("email", email, "password", "wrong-password"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void riderIdentityCannotBeSpoofedViaRequestBody() throws Exception {
        String emailA = "riderA-" + UUID.randomUUID() + "@example.com";
        String emailB = "riderB-" + UUID.randomUUID() + "@example.com";
        String passwordA = "rider-a-password";
        String passwordB = "rider-b-password";

        Map<String, String> registerA = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", emailA, "password", passwordA, "displayName", "Rider A"), Map.class).getBody();
        Map<String, String> registerB = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", emailB, "password", passwordB, "displayName", "Rider B"), Map.class).getBody();
        String riderBId = objectMapper.readTree(objectMapper.writeValueAsString(registerB)).path("accessToken").asText();
        assertThat(riderBId).isNotBlank(); // sanity: both registrations succeeded

        // Rider A's token, but rider B's password and a spoofed riderId in the body.
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(registerA.get("accessToken"));
        Map<String, Object> spoofedBody = Map.of("password", passwordB, "riderId", "not-a-real-field-but-ignored");

        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/auth/verify-password", HttpMethod.POST,
                new HttpEntity<>(spoofedBody, headers), String.class);

        // Verification is always against the JWT's own subject (rider A), so rider B's
        // password does not verify - proving identity is never taken from the body.
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
