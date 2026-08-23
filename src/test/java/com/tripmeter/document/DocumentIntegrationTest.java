package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmeter.AbstractIntegrationTest;
import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.time.Duration;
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

class DocumentIntegrationTest extends AbstractIntegrationTest {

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

    private static byte[] validJpegBytes() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    private ResponseEntity<Map> upload(HttpHeaders authHeaders, byte[] content, String filename, String docType, LocalDate expiryDate) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        body.add("docType", docType);
        body.add("title", "Test Document");
        if (expiryDate != null) {
            body.add("expiryDate", expiryDate.toString());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.addAll(authHeaders);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        return restTemplate.postForEntity("/api/v1/documents", new HttpEntity<>(body, headers), Map.class);
    }

    @Test
    void uploadListUrlAndDeleteRoundTrip() throws Exception {
        when(storageService.presignedGet(anyString(), any(Duration.class)))
                .thenReturn(new URL("http://localhost:8080/api/v1/files/local?key=fake-key&exp=0&sig=abc"));
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());
        doNothing().when(storageService).delete(anyString());

        HttpHeaders headers = registerAndAuthHeaders();
        ResponseEntity<Map> uploadResponse = upload(headers, validJpegBytes(), "licence.jpg", "DRIVING_LICENCE", null);
        assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(uploadResponse.getBody().get("mimeType")).isEqualTo("image/jpeg");
        String documentId = (String) uploadResponse.getBody().get("id");

        ResponseEntity<List> listResponse = restTemplate.exchange(
                "/api/v1/documents", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        assertThat(listResponse.getBody()).hasSize(1);

        ResponseEntity<Map> urlResponse = restTemplate.exchange(
                "/api/v1/documents/" + documentId + "/url", HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(urlResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((String) urlResponse.getBody().get("url")).contains("fake-key");

        ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                "/api/v1/documents/" + documentId, HttpMethod.DELETE, new HttpEntity<>(headers), Void.class);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(storageService).delete(anyString());

        ResponseEntity<List> listAfterDelete = restTemplate.exchange(
                "/api/v1/documents", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        assertThat(listAfterDelete.getBody()).isEmpty();
    }

    @Test
    void rejectsAFileThatDoesNotMatchAnyAllowedMagicBytesRegardlessOfDeclaredType() {
        HttpHeaders headers = registerAndAuthHeaders();
        // MZ header (a Windows executable) renamed with a .pdf extension and declared as a PDF.
        byte[] exeBytes = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};

        ResponseEntity<Map> response = upload(headers, exeBytes, "totally-a.pdf", "OTHER", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code")).isEqualTo("UNSUPPORTED_FILE_TYPE");
    }

    @Test
    void whenStorageDeleteFailsTheDatabaseRowSurvivesAndTheFailureIsSurfaced() throws Exception {
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());
        doThrow(new BusinessException(ErrorCode.INTERNAL_ERROR, "Storage backend is unreachable"))
                .when(storageService).delete(anyString());

        HttpHeaders headers = registerAndAuthHeaders();
        Map<String, Object> uploaded = upload(headers, validJpegBytes(), "rc.jpg", "RC", null).getBody();
        String documentId = (String) uploaded.get("id");

        ResponseEntity<String> deleteResponse = restTemplate.exchange(
                "/api/v1/documents/" + documentId, HttpMethod.DELETE, new HttpEntity<>(headers), String.class);
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        ResponseEntity<List> listAfterFailedDelete = restTemplate.exchange(
                "/api/v1/documents", HttpMethod.GET, new HttpEntity<>(headers), List.class);
        assertThat(listAfterFailedDelete.getBody()).hasSize(1);
    }

    @Test
    void expiryStatusIsComputedFromExpiryDate() throws Exception {
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());

        HttpHeaders headers = registerAndAuthHeaders();
        LocalDate pastDate = LocalDate.now().minusDays(3);
        Map<String, Object> uploaded = upload(headers, validJpegBytes(), "insurance.jpg", "INSURANCE", pastDate).getBody();

        assertThat(uploaded.get("expiryStatus")).isEqualTo("EXPIRED");
        assertThat(((Number) uploaded.get("daysRemaining")).longValue()).isNegative();
    }

    @Test
    void riderCannotAccessOrDeleteAnotherRidersDocumentByGuessingItsId() throws Exception {
        doNothing().when(storageService).upload(anyString(), any(byte[].class), anyString());

        HttpHeaders headersB = registerAndAuthHeaders();
        Map<String, Object> docB = upload(headersB, validJpegBytes(), "b-doc.jpg", "RC", null).getBody();
        String documentId = (String) docB.get("id");

        HttpHeaders headersA = registerAndAuthHeaders();

        ResponseEntity<String> urlAttempt = restTemplate.exchange(
                "/api/v1/documents/" + documentId + "/url", HttpMethod.GET, new HttpEntity<>(headersA), String.class);
        assertThat(urlAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> deleteAttempt = restTemplate.exchange(
                "/api/v1/documents/" + documentId, HttpMethod.DELETE, new HttpEntity<>(headersA), String.class);
        assertThat(deleteAttempt.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
