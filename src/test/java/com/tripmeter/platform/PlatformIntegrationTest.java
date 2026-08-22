package com.tripmeter.platform;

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

class PlatformIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private HttpHeaders registerAndAuthHeaders() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map body = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) body.get("accessToken"));
        return headers;
    }

    @Test
    void listIncludesAllSystemPlatforms() {
        HttpHeaders headers = registerAndAuthHeaders();
        ResponseEntity<List> response = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.GET, new HttpEntity<>(headers), List.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<String> codes = response.getBody().stream()
                .map(p -> (String) ((Map<?, ?>) p).get("code"))
                .toList();
        assertThat(codes).contains("SWIGGY", "ZOMATO", "BLINKIT", "ZEPTO", "RAPIDO", "UBER", "OLA");
    }

    @Test
    void riderCanCreateACustomPlatformAndSeesItInTheList() {
        HttpHeaders headers = registerAndAuthHeaders();

        ResponseEntity<Map> create = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "MY_LOCAL_APP", "displayName", "My Local App"), headers), Map.class);
        assertThat(create.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(create.getBody().get("system")).isEqualTo(false);

        ResponseEntity<List> list = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        assertThat(list.getBody().stream().anyMatch(p -> "MY_LOCAL_APP".equals(((Map<?, ?>) p).get("code")))).isTrue();
    }

    @Test
    void duplicateCustomCodeForTheSameRiderIsRejected() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, String> body = Map.of("code", "DUPE_CODE", "displayName", "Dupe");

        assertThat(restTemplate.exchange("/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(body, headers), Map.class).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.exchange("/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(body, headers), String.class).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void twoDifferentRidersCanReuseTheSameCustomCode() {
        HttpHeaders headersA = registerAndAuthHeaders();
        HttpHeaders headersB = registerAndAuthHeaders();
        Map<String, String> body = Map.of("code", "SHARED_CODE", "displayName", "Shared");

        assertThat(restTemplate.exchange("/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(body, headersA), Map.class).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.exchange("/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(body, headersB), Map.class).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void customCodeCannotCollideWithASystemPlatformCode() {
        HttpHeaders headers = registerAndAuthHeaders();
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.POST,
                new HttpEntity<>(Map.of("code", "SWIGGY", "displayName", "Fake Swiggy"), headers), String.class);
        // The DB's partial unique indexes alone would allow this (a rider's own
        // (rider_id, code) pair is a separate key space from the system rows), which
        // would leave two platforms named SWIGGY in this rider's list - confusing now
        // and ambiguous for anything that looks a platform up by code later. Rejected
        // at the service layer instead.
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).contains("ALREADY_EXISTS");
    }
}
