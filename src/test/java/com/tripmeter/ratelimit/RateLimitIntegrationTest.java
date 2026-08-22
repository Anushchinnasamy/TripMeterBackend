package com.tripmeter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmeter.AbstractIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

/**
 * The only integration test in the suite that runs with a real, tight rate
 * limit rather than {@code application-test.yml}'s generous default -
 * overriding just {@code auth-per-ip-per-minute} here keeps this the one
 * class where the actual 429 behavior is exercised end-to-end, without
 * touching the limit every other integration test relies on staying high.
 *
 * <p><b>Deliberately doesn't use the shared {@code TestRestTemplate} bean.</b>
 * That bean picks up Apache HttpClient5 (added in Phase 2, see the pom.xml
 * comment on that dependency) whose default {@code HttpRequestRetryStrategy}
 * treats {@code 429} as retryable and transparently retries after honoring
 * {@code Retry-After} - which, at this limit's real 60s window, silently
 * turns every rejected call into an invisible ~60s wait followed by a
 * successful retry, so no 429 the test asserts on would ever actually
 * surface. A bare {@code RestTemplate} on the JDK's own
 * {@code SimpleClientHttpRequestFactory} has no such retry behavior, so this
 * test builds its own instead of reusing the shared one.
 */
class RateLimitIntegrationTest extends AbstractIntegrationTest {

    @DynamicPropertySource
    static void lowerAuthLimit(DynamicPropertyRegistry registry) {
        registry.add("tripmeter.rate-limit.auth-per-ip-per-minute", () -> "5");
    }

    @LocalServerPort
    private int port;

    private ResponseEntity<Map> post(String path, Map<String, String> body) {
        RestTemplate restTemplate = new RestTemplate(new SimpleClientHttpRequestFactory());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        try {
            return restTemplate.postForEntity("http://localhost:" + port + path, new HttpEntity<>(body, headers), Map.class);
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).headers(e.getResponseHeaders()).body(e.getResponseBodyAs(Map.class));
        }
    }

    @Test
    void exceedingTheAuthLimitReturns429WithRetryAfter() {
        Map<String, String> badLogin = Map.of("email", "nobody-" + UUID.randomUUID() + "@example.com", "password", "x");

        int rejected = 0;
        ResponseEntity<Map> last = null;
        for (int i = 0; i < 8; i++) {
            last = post("/api/v1/auth/login", badLogin);
            if (last.getStatusCode().value() == 429) {
                rejected++;
            }
        }

        assertThat(rejected).isGreaterThan(0);
        assertThat(last.getStatusCode().value()).isEqualTo(429);
        assertThat(last.getHeaders().getFirst("Retry-After")).isEqualTo("60");
        assertThat(last.getBody().get("code")).isEqualTo("RATE_LIMITED");
    }

    @Test
    void requestsFromDifferentPathsUnderAuthShareTheSameIpBucket() {
        // register and login are both under /api/v1/auth/**, so they share one
        // counter per client IP rather than each getting their own quota.
        int rejected = 0;
        for (int i = 0; i < 8; i++) {
            String path = i % 2 == 0 ? "/api/v1/auth/login" : "/api/v1/auth/register";
            Map<String, String> body = path.endsWith("register")
                    ? Map.of("email", "seed-" + UUID.randomUUID() + "@example.com", "password", "correct-horse-battery",
                            "displayName", "Rider")
                    : Map.of("email", "nobody-" + UUID.randomUUID() + "@example.com", "password", "x");
            ResponseEntity<Map> response = post(path, body);
            if (response.getStatusCode().value() == 429) {
                rejected++;
            }
        }

        assertThat(rejected).isGreaterThan(0);
    }
}
