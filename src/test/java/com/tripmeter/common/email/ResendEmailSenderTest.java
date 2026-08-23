package com.tripmeter.common.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Covers the HTTP call itself - request shape, headers, the
 * short-circuit-before-any-call when unconfigured. Deliberately doesn't
 * exercise the {@code @CircuitBreaker}/{@code @Retry} degrade-to-FAILED
 * path here: those annotations only take effect through Spring's AOP proxy
 * around a real bean, not on a plain {@code new ResendEmailSender(...)} in
 * a unit test - same reason {@code fuel.HttpFuelPriceProvider} (the other
 * resilience4j-wrapped external call in this project) has no dedicated unit
 * test of its own failure path either. {@code DocumentReminderServiceTest}
 * covers the FAILED outcome at the right level: against the {@link EmailSender}
 * interface, exactly how a caller actually observes it.
 */
class ResendEmailSenderTest {

    @Test
    void blankApiKeyShortCircuitsWithoutAnyHttpCall() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ResendEmailSender sender = new ResendEmailSender(builder, "", "Trip Meter <reminders@example.com>");

        EmailSender.SendResult result = sender.send("rider@example.com", "subject", "<p>body</p>");

        assertThat(result).isEqualTo(EmailSender.SendResult.NOT_CONFIGURED);
        server.verify(); // no requests expected
    }

    @Test
    void successfulSendCallsResendWithTheExpectedRequest() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(jsonPath("$.to[0]").value("rider@example.com"))
                .andExpect(jsonPath("$.subject").value("Your RC expires in 7 days"))
                .andRespond(withSuccess("{\"id\":\"abc123\"}", MediaType.APPLICATION_JSON));

        ResendEmailSender sender = new ResendEmailSender(builder, "test-api-key", "Trip Meter <reminders@example.com>");
        EmailSender.SendResult result = sender.send("rider@example.com", "Your RC expires in 7 days", "<p>body</p>");

        assertThat(result).isEqualTo(EmailSender.SendResult.SENT);
        server.verify();
    }
}
