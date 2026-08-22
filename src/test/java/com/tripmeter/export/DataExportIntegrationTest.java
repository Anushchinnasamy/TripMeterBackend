package com.tripmeter.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;

import com.tripmeter.AbstractIntegrationTest;
import com.tripmeter.document.StorageService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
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

class DataExportIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @MockBean
    private StorageService storageService;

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
    void exportIncludesRealUnmaskedDataAcrossEveryFeature() throws Exception {
        HttpHeaders headers = registerAndAuthHeaders();

        // Profile with real recovery phone (masked everywhere else in the normal API)
        Map<String, Object> profileBody = Map.of(
                "fullName", "Real Name", "recoveryPhone", "9876543210", "city", "Chennai", "preferredLanguage", "en");
        restTemplate.exchange("/api/v1/me", HttpMethod.PUT, new HttpEntity<>(profileBody, headers), Map.class);

        // Vehicle with a real registration number (masked everywhere else)
        Map<String, Object> vehicleBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11AB1234", "tankCapacityL", 13.0, "currentOdometer", 0.0);
        restTemplate.exchange("/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(vehicleBody, headers), Map.class);

        // Loan with a real account number (masked everywhere else)
        Map<String, Object> loanBody = Map.of(
                "lenderName", "HDFC Bank", "accountNumber", "1234567890123456", "principal", 50000,
                "annualInterestRate", 12.0, "tenureMonths", 12, "firstEmiDate", "2026-01-05");
        restTemplate.exchange("/api/v1/loans", HttpMethod.POST, new HttpEntity<>(loanBody, headers), Map.class);

        // One-off expense
        Map<String, Object> expenseBody = Map.of(
                "category", "PARKING", "amount", 50.0, "incurredAt", Instant.now().toString(),
                "clientUuid", UUID.randomUUID().toString());
        restTemplate.exchange("/api/v1/expenses", HttpMethod.POST, new HttpEntity<>(expenseBody, headers), Map.class);

        // A document
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());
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
        uploadHeaders.addAll(headers);
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        restTemplate.postForEntity("/api/v1/documents", new HttpEntity<>(uploadBody, uploadHeaders), Map.class);

        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/me/export", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        Map<String, Object> sections = (Map<String, Object>) response.getBody().get("sections");
        assertThat(sections).containsKeys(
                "profile", "vehicles", "customPlatforms", "shifts", "fuelEntries", "chargeEntries", "expenses",
                "recurringExpenses", "loans", "manualMonthlyEntries", "documents");

        Map<String, Object> profile = (Map<String, Object>) sections.get("profile");
        assertThat(profile.get("recoveryPhone")).isEqualTo("9876543210");

        List<Map<String, Object>> vehicles = (List<Map<String, Object>>) sections.get("vehicles");
        assertThat(vehicles).hasSize(1);
        assertThat(vehicles.get(0).get("registrationNo")).isEqualTo("TN11AB1234");

        List<Map<String, Object>> loans = (List<Map<String, Object>>) sections.get("loans");
        assertThat(loans).hasSize(1);
        assertThat(loans.get(0).get("accountNumber")).isEqualTo("1234567890123456");
        assertThat((List<?>) loans.get(0).get("schedule")).isNotEmpty();

        List<Map<String, Object>> expenses = (List<Map<String, Object>>) sections.get("expenses");
        assertThat(expenses).hasSize(1);

        List<Map<String, Object>> documents = (List<Map<String, Object>>) sections.get("documents");
        assertThat(documents).hasSize(1);
    }
}
