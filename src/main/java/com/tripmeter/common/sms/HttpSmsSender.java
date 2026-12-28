package com.tripmeter.common.sms;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls a configurable external SMS endpoint. No specific provider has been
 * chosen or contracted with yet, so {@code tripmeter.sms.provider-url} is
 * blank by default in every profile - the same placeholder-until-configured
 * pattern as {@code tripmeter.mail.*} and {@code tripmeter.fuel-price.*} -
 * and this degrades to {@code NOT_CONFIGURED} rather than failing a deploy
 * that hasn't set up SMS yet.
 *
 * <p>Expected provider contract: {@code POST} JSON
 * {@code {"to": "+91...", "message": "...", "senderId": "TRPMTR"}} (the
 * {@code senderId} field is omitted when {@code SMS_SENDER_ID} is blank) with
 * an {@code Authorization: Bearer <SMS_API_KEY>} header when
 * {@code SMS_API_KEY} is set; any 2xx response counts as sent. That is the
 * generic shape most transactional-SMS APIs accept or can be adapted to with
 * a thin relay; if a chosen vendor's contract differs (form encoding,
 * template ids, DLT registration fields for Indian SMS), adjust this class -
 * not its interface or caller - once the vendor is picked.
 */
@Slf4j
@Component
public class HttpSmsSender implements SmsSender {

    private static final String INSTANCE_NAME = "smsSender";

    private final RestClient restClient;
    private final String providerUrl;
    private final String apiKey;
    private final String senderId;

    public HttpSmsSender(
            RestClient.Builder restClientBuilder,
            @Value("${tripmeter.sms.provider-url}") String providerUrl,
            @Value("${tripmeter.sms.api-key}") String apiKey,
            @Value("${tripmeter.sms.sender-id}") String senderId) {
        this.restClient = restClientBuilder.build();
        this.providerUrl = providerUrl;
        this.apiKey = apiKey;
        this.senderId = senderId;
    }

    @Override
    @CircuitBreaker(name = INSTANCE_NAME, fallbackMethod = "failed")
    @Retry(name = INSTANCE_NAME)
    public SendResult send(String toPhoneNumber, String message) {
        if (providerUrl == null || providerUrl.isBlank()) {
            return SendResult.NOT_CONFIGURED;
        }

        Map<String, String> request = new LinkedHashMap<>();
        request.put("to", toPhoneNumber);
        request.put("message", message);
        if (senderId != null && !senderId.isBlank()) {
            request.put("senderId", senderId);
        }

        RestClient.RequestBodySpec spec = restClient.post()
                .uri(providerUrl)
                .contentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            spec = spec.header("Authorization", "Bearer " + apiKey);
        }
        spec.body(request).retrieve().toBodilessEntity();
        return SendResult.SENT;
    }

    @SuppressWarnings("unused")
    private SendResult failed(String toPhoneNumber, String message, Throwable throwable) {
        // Never log the message itself - it carries the OTP.
        log.warn("SMS send failed: {}", throwable.getMessage());
        return SendResult.FAILED;
    }
}
