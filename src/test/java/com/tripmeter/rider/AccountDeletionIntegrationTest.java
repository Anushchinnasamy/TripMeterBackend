package com.tripmeter.rider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;

import com.tripmeter.AbstractIntegrationTest;
import com.tripmeter.document.StorageService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class AccountDeletionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @MockBean
    private StorageService storageService;

    private record RiderContext(HttpHeaders headers, String email, String refreshToken) {
    }

    private RiderContext register() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map body = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth((String) body.get("accessToken"));
        return new RiderContext(headers, email, (String) body.get("refreshToken"));
    }

    private void stepUp(RiderContext ctx) {
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/auth/verify-password", HttpMethod.POST,
                new HttpEntity<>(Map.of("password", "correct-horse-battery"), ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void deletionWithoutStepUpIsRejected() {
        RiderContext ctx = register();
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/me", HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().get("code")).isEqualTo("STEP_UP_REQUIRED");
    }

    @Test
    void deletionScrubsProfileRevokesTokensAndBlocksFutureLogin() throws Exception {
        RiderContext ctx = register();
        restTemplate.exchange("/api/v1/me", HttpMethod.PUT,
                new HttpEntity<>(Map.of(
                        "fullName", "Real Name", "recoveryPhone", "9876543210", "city", "Chennai",
                        "preferredLanguage", "en"),
                        ctx.headers()),
                Map.class);

        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());
        doNothing().when(storageService).delete(anyString());
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        MultiValueMap<String, Object> uploadBody = new LinkedMultiValueMap<>();
        uploadBody.add("file", new ByteArrayResource(out.toByteArray()) {
            @Override
            public String getFilename() {
                return "licence.jpg";
            }
        });
        uploadBody.add("docType", "DRIVING_LICENCE");
        uploadBody.add("title", "Licence");
        HttpHeaders uploadHeaders = new HttpHeaders();
        uploadHeaders.addAll(ctx.headers());
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<Map> uploaded = restTemplate.postForEntity(
                "/api/v1/documents", new HttpEntity<>(uploadBody, uploadHeaders), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        stepUp(ctx);
        ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                "/api/v1/me", HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        verify(storageService).delete(anyString());

        // Documents gone
        ResponseEntity<List> documents = restTemplate.exchange(
                "/api/v1/documents", HttpMethod.GET, new HttpEntity<>(ctx.headers()), List.class);
        assertThat(documents.getBody()).isEmpty();

        // Profile PII scrubbed (still readable within the still-valid access token's window)
        ResponseEntity<Map> profile = restTemplate.exchange(
                "/api/v1/me", HttpMethod.GET, new HttpEntity<>(ctx.headers()), Map.class);
        assertThat(profile.getBody().get("fullName")).isNull();
        assertThat(profile.getBody().get("city")).isNull();

        // Login now rejected
        ResponseEntity<Map> loginResponse = restTemplate.postForEntity(
                "/api/v1/auth/login", Map.of("email", ctx.email(), "password", "correct-horse-battery"), Map.class);
        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // Refresh token revoked
        ResponseEntity<Map> refreshResponse = restTemplate.postForEntity(
                "/api/v1/auth/refresh", Map.of("refreshToken", ctx.refreshToken()), Map.class);
        assertThat(refreshResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void deletionIsIdempotentWhenCalledTwice() {
        RiderContext ctx = register();
        stepUp(ctx);
        restTemplate.exchange("/api/v1/me", HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);

        stepUp(ctx);
        ResponseEntity<Void> secondDelete = restTemplate.exchange(
                "/api/v1/me", HttpMethod.DELETE, new HttpEntity<>(ctx.headers()), Void.class);
        assertThat(secondDelete.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }
}
