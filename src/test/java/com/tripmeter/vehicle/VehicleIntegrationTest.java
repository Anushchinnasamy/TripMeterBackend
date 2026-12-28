package com.tripmeter.vehicle;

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

class VehicleIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private String registerAndGetToken() {
        String email = "rider-" + UUID.randomUUID() + "@example.com";
        Map body = restTemplate.postForEntity("/api/v1/auth/register",
                Map.of("email", email, "password", "correct-horse-battery", "displayName", "Test Rider"),
                Map.class).getBody();
        return (String) body.get("accessToken");
    }

    private HttpHeaders authHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> createPetrol(HttpHeaders headers, String nickname, String registrationNo) {
        Map<String, Object> body = Map.of(
                "nickname", nickname,
                "make", "Royal Enfield",
                "model", "Hunter 350",
                "type", "PETROL",
                "registrationNo", registrationNo,
                "tankCapacityL", 13.0,
                "currentOdometer", 1000.0,
                "serviceIntervalKm", 3000.0);
        ResponseEntity<Map> response = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    @Test
    void createRejectsWrongFieldsForType() {
        HttpHeaders headers = authHeaders(registerAndGetToken());

        Map<String, Object> petrolWithBattery = Map.of(
                "nickname", "Bad", "make", "X", "model", "Y", "type", "PETROL",
                "registrationNo", "TN11AB1234", "tankCapacityL", 13.0, "batteryKwh", 5.0);
        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(petrolWithBattery, headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("INVALID_VEHICLE_TYPE_FIELDS");

        Map<String, Object> evMissingBattery = Map.of(
                "nickname", "Bad2", "make", "X", "model", "Y", "type", "EV", "registrationNo", "TN11AB5678");
        ResponseEntity<String> response2 = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.POST, new HttpEntity<>(evMissingBattery, headers), String.class);
        assertThat(response2.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createListGetUpdateRoundTripWithServiceDue() {
        HttpHeaders headers = authHeaders(registerAndGetToken());
        Map<String, Object> created = createPetrol(headers, "Hunter", "TN11AB1234");
        String vehicleId = (String) created.get("id");

        Map<String, Object> serviceDue = (Map<String, Object>) created.get("serviceDue");
        // lastServiceOdometer not set yet -> service tracking not configured.
        assertThat(serviceDue).isNull();
        assertThat(created.get("registrationNoMasked")).asString().doesNotContain("TN11AB1234");

        ResponseEntity<java.util.List> list = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.GET, new HttpEntity<>(headers), java.util.List.class);
        assertThat(list.getBody()).hasSize(1);

        Map<String, Object> update = Map.of(
                "nickname", "Hunter Renamed", "make", "Royal Enfield", "model", "Hunter 350",
                "registrationNo", "TN11AB1234", "tankCapacityL", 13.0,
                "currentOdometer", 2700.0, "serviceIntervalKm", 3000.0,
                "lastServiceOdometer", 0.0);
        ResponseEntity<Map> updateResponse = restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId, HttpMethod.PUT, new HttpEntity<>(update, headers), Map.class);
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResponse.getBody().get("nickname")).isEqualTo("Hunter Renamed");
        Map<String, Object> dueAfterUpdate = (Map<String, Object>) updateResponse.getBody().get("serviceDue");
        assertThat(dueAfterUpdate.get("status")).isEqualTo("WARNING");

        // Odometer regression is rejected.
        Map<String, Object> regress = Map.of(
                "nickname", "Hunter Renamed", "make", "Royal Enfield", "model", "Hunter 350",
                "registrationNo", "TN11AB1234", "tankCapacityL", 13.0, "currentOdometer", 100.0);
        ResponseEntity<String> regressResponse = restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId, HttpMethod.PUT, new HttpEntity<>(regress, headers), String.class);
        assertThat(regressResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(regressResponse.getBody()).contains("ODOMETER_REGRESSION");
    }

    @Test
    void activatingAVehicleDeactivatesThePreviousActiveOfTheSameType() {
        HttpHeaders headers = authHeaders(registerAndGetToken());
        Map<String, Object> first = createPetrol(headers, "Bike One", "TN11AB0001");
        Map<String, Object> second = createPetrol(headers, "Bike Two", "TN11AB0002");
        assertThat(first.get("active")).isEqualTo(true);
        assertThat(second.get("active")).isEqualTo(true);

        ResponseEntity<Map> activateSecond = restTemplate.exchange(
                "/api/v1/vehicles/" + second.get("id") + "/activate", HttpMethod.POST,
                new HttpEntity<>(headers), Map.class);
        assertThat(activateSecond.getBody().get("active")).isEqualTo(true);

        ResponseEntity<Map> firstAfter = restTemplate.exchange(
                "/api/v1/vehicles/" + first.get("id"), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(firstAfter.getBody().get("active")).isEqualTo(false);
    }

    @Test
    void archivedVehicleIsNeverDeletedAndStillResolvesById() {
        HttpHeaders headers = authHeaders(registerAndGetToken());
        Map<String, Object> vehicle = createPetrol(headers, "Old Bike", "TN11AB9999");
        String vehicleId = (String) vehicle.get("id");

        ResponseEntity<Map> archived = restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId + "/archive", HttpMethod.POST, new HttpEntity<>(headers), Map.class);
        assertThat(archived.getBody().get("archived")).isEqualTo(true);
        assertThat(archived.getBody().get("active")).isEqualTo(false);

        // excluded from the default list...
        ResponseEntity<java.util.List> defaultList = restTemplate.exchange(
                "/api/v1/vehicles", HttpMethod.GET, new HttpEntity<>(headers), java.util.List.class);
        assertThat(defaultList.getBody()).isEmpty();

        // ...but still fully resolvable by id, exactly as historical shifts will need.
        ResponseEntity<Map> byId = restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
        assertThat(byId.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(byId.getBody().get("nickname")).isEqualTo("Old Bike");

        ResponseEntity<java.util.List> includeArchived = restTemplate.exchange(
                "/api/v1/vehicles?includeArchived=true", HttpMethod.GET, new HttpEntity<>(headers), java.util.List.class);
        assertThat(includeArchived.getBody()).hasSize(1);

        // ...and activating it un-archives and reactivates it.
        ResponseEntity<Map> reactivated = restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId + "/activate", HttpMethod.POST, new HttpEntity<>(headers), Map.class);
        assertThat(reactivated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reactivated.getBody().get("archived")).isEqualTo(false);
        assertThat(reactivated.getBody().get("active")).isEqualTo(true);
    }

    @Test
    void riderCannotAccessAnotherRidersVehicleByGuessingItsId() {
        HttpHeaders headersA = authHeaders(registerAndGetToken());
        HttpHeaders headersB = authHeaders(registerAndGetToken());
        Map<String, Object> vehicleB = createPetrol(headersB, "B's Bike", "TN11AB0007");
        String vehicleId = (String) vehicleB.get("id");

        assertThat(restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId, HttpMethod.GET, new HttpEntity<>(headersA), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId + "/activate", HttpMethod.POST, new HttpEntity<>(headersA), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(restTemplate.exchange(
                "/api/v1/vehicles/" + vehicleId + "/archive", HttpMethod.POST, new HttpEntity<>(headersA), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
