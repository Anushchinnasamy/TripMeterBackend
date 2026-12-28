package com.tripmeter.common.email;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Calls <a href="https://resend.com/docs/api-reference/emails/send-email">Resend's
 * send-email endpoint</a> directly rather than pulling in a vendor SDK for a
 * single POST - same "boring, explicit Java" call as {@code fuel.HttpFuelPriceProvider}
 * for the fuel-price vendor. {@code tripmeter.mail.api-key} is blank by
 * default in every profile until a real Resend account exists - the same
 * placeholder-until-configured pattern as {@code tripmeter.sms.*} and
 * {@code tripmeter.fuel-price.*}, so this degrades to {@code NOT_CONFIGURED}
 * rather than failing a deploy that hasn't set up transactional email yet.
 *
 * <p>Picking Resend specifically (over Brevo, the CLAUDE.md spec's other
 * named option) because its API is a single authenticated JSON POST with no
 * separate sender-verification-flow quirks to model here - if Brevo is
 * preferred instead, swap this one class for a {@code BrevoEmailSender}
 * behind the same {@link EmailSender} interface; nothing else in the
 * codebase would need to change.
 */
@Slf4j
@Component
public class ResendEmailSender implements EmailSender {

    private static final String INSTANCE_NAME = "emailSender";
    private static final String RESEND_API_URL = "https://api.resend.com/emails";

    private final RestClient restClient;
    private final String apiKey;
    private final String fromAddress;

    public ResendEmailSender(
            RestClient.Builder restClientBuilder,
            @Value("${tripmeter.mail.api-key}") String apiKey,
            @Value("${tripmeter.mail.from-address}") String fromAddress) {
        this.restClient = restClientBuilder.build();
        this.apiKey = apiKey;
        this.fromAddress = fromAddress;
    }

    @Override
    @CircuitBreaker(name = INSTANCE_NAME, fallbackMethod = "failed")
    @Retry(name = INSTANCE_NAME)
    public SendResult send(String toAddress, String subject, String htmlBody) {
        if (apiKey == null || apiKey.isBlank()) {
            return SendResult.NOT_CONFIGURED;
        }

        SendEmailRequest request = new SendEmailRequest(fromAddress, List.of(toAddress), subject, htmlBody);
        restClient.post()
                .uri(RESEND_API_URL)
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toBodilessEntity();
        return SendResult.SENT;
    }

    @SuppressWarnings("unused")
    private SendResult failed(String toAddress, String subject, String htmlBody, Throwable throwable) {
        log.warn("Email send to {} failed: {}", toAddress, throwable.getMessage());
        return SendResult.FAILED;
    }

    private record SendEmailRequest(String from, List<String> to, String subject, String html) {
    }
}
