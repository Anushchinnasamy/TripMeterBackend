package com.tripmeter.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.tripmeter.AbstractIntegrationTest;
import com.tripmeter.common.IndiaTime;
import com.tripmeter.document.StorageService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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

class JobsIntegrationTest extends AbstractIntegrationTest {

    private static final String VALID_TOKEN = "test-job-runner-token";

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

    private ResponseEntity<Map> runJobs(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.set("X-Job-Token", token);
        }
        return restTemplate.exchange("/api/v1/jobs/run", HttpMethod.POST, new HttpEntity<>(headers), Map.class);
    }

    @Test
    void missingOrWrongTokenIsRejected() {
        assertThat(runJobs(null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(runJobs("wrong-token").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validTokenRunsAllThreeJobsWithNoPendingWork() {
        ResponseEntity<Map> response = runJobs(VALID_TOKEN);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsKeys(
                "documentRemindersSent", "emiInstallmentsMarkedLate", "outboxProcessed", "outboxDeadLettered");
    }

    @Test
    void documentReminderJobActuallyFiresForAnExpiringDocument() throws Exception {
        when(storageService.presignedGet(anyString(), any(Duration.class)))
                .thenReturn(new URL("https://example.r2.cloudflarestorage.com/fake-key?signature=abc"));
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());

        HttpHeaders headers = registerAndAuthHeaders();
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(out.toByteArray()) {
            @Override
            public String getFilename() {
                return "licence.jpg";
            }
        });
        body.add("docType", "DRIVING_LICENCE");
        body.add("title", "Licence");
        body.add("expiryDate", LocalDate.now().plusDays(7).toString());
        HttpHeaders multipartHeaders = new HttpHeaders();
        multipartHeaders.addAll(headers);
        multipartHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<Map> uploaded = restTemplate.postForEntity(
                "/api/v1/documents", new HttpEntity<>(body, multipartHeaders), Map.class);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<Map> response = runJobs(VALID_TOKEN);
        assertThat((Integer) response.getBody().get("documentRemindersSent")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void emiOverdueSweepMarksAPastDueInstallmentLate() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> loanBody = Map.of(
                "lenderName", "HDFC Bank",
                "accountNumber", "1234567890123456",
                "principal", 50000,
                "annualInterestRate", 12.0,
                "tenureMonths", 12,
                "firstEmiDate", "2026-01-05");
        ResponseEntity<Map> loan = restTemplate.exchange(
                "/api/v1/loans", HttpMethod.POST, new HttpEntity<>(loanBody, headers), Map.class);
        assertThat(loan.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String loanId = (String) loan.getBody().get("id");

        runJobs(VALID_TOKEN);

        ResponseEntity<Map> schedule = restTemplate.exchange(
                "/api/v1/loans/" + loanId + "/schedule?page=0&size=1", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        List<Map<String, Object>> installments = (List<Map<String, Object>>) schedule.getBody().get("content");
        assertThat(installments.get(0).get("status")).isEqualTo("LATE");
    }

    @Test
    void outboxDrainComputesARealDailySummaryFromAPendingShiftEvent() {
        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> vehicleBody = Map.of(
                "nickname", "Hunter", "make", "Royal Enfield", "model", "Hunter 350", "type", "PETROL",
                "registrationNo", "TN11AB" + (int) (Math.random() * 9999), "tankCapacityL", 13.0, "currentOdometer", 0.0);
        Map<String, Object> vehicle = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(vehicleBody, headers), Map.class).getBody();
        String vehicleId = (String) vehicle.get("id");

        ResponseEntity<List> platforms = restTemplate.exchange(
                "/api/v1/platforms", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        String platformId = (String) ((Map<?, ?>) platforms.getBody().stream()
                .filter(p -> "SWIGGY".equals(((Map<?, ?>) p).get("code")))
                .findFirst().orElseThrow()).get("id");

        Instant shiftStart = Instant.now().minusSeconds(3600);
        Map<String, Object> shiftBody = Map.of(
                "vehicleId", vehicleId, "platformId", platformId,
                "startedAt", shiftStart.toString(), "endedAt", Instant.now().toString(),
                "grossEarnings", 600.0, "startOdometer", 0.0, "endOdometer", 25.0,
                "clientUuid", UUID.randomUUID().toString());
        ResponseEntity<Map> shift = restTemplate.exchange(
                "/api/v1/shifts", HttpMethod.POST, new HttpEntity<>(shiftBody, headers), Map.class);
        assertThat(shift.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<Map> jobsResponse = runJobs(VALID_TOKEN);
        assertThat((Integer) jobsResponse.getBody().get("outboxProcessed")).isGreaterThanOrEqualTo(1);

        String shiftDate = IndiaTime.toDate(shiftStart).toString();
        ResponseEntity<List> daily = restTemplate.exchange(
                "/api/v1/earnings/daily?date=" + shiftDate, HttpMethod.GET, new HttpEntity<>(headers), List.class);
        assertThat(daily.getBody()).hasSize(1);
    }
}
