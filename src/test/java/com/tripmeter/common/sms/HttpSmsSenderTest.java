package com.tripmeter.common.sms;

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
 * short-circuit-before-any-call when unconfigured. Like
 * {@code ResendEmailSenderTest}, this deliberately doesn't exercise the
 * {@code @CircuitBreaker}/{@code @Retry} degrade-to-FAILED path: those
 * annotations only take effect through Spring's AOP proxy around a real
 * bean. {@code OtpServiceTest} covers the FAILED outcome at the right level:
 * against the {@link SmsSender} interface, exactly how the caller sees it.
 */
class HttpSmsSenderTest {

    @Test
    void blankProviderUrlShortCircuitsWithoutAnyHttpCall() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        HttpSmsSender sender = new HttpSmsSender(builder, "", "test-api-key", "TRPMTR");

        SmsSender.SendResult result = sender.send("+919999999999", "code 123456");

        assertThat(result).isEqualTo(SmsSender.SendResult.NOT_CONFIGURED);
        server.verify(); // no requests expected
    }

    @Test
    void successfulSendPostsTheDocumentedContract() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://sms.example.com/send"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-api-key"))
                .andExpect(jsonPath("$.to").value("+919999999999"))
                .andExpect(jsonPath("$.message").value("code 123456"))
                .andExpect(jsonPath("$.senderId").value("TRPMTR"))
                .andRespond(withSuccess("{\"id\":\"abc123\"}", MediaType.APPLICATION_JSON));

        HttpSmsSender sender =
                new HttpSmsSender(builder, "https://sms.example.com/send", "test-api-key", "TRPMTR");
        SmsSender.SendResult result = sender.send("+919999999999", "code 123456");

        assertThat(result).isEqualTo(SmsSender.SendResult.SENT);
        server.verify();
    }

    @Test
    void blankApiKeyAndSenderIdAreOmitted() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://sms.example.com/send"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.senderId").doesNotExist())
                .andRespond(withSuccess());

        HttpSmsSender sender = new HttpSmsSender(builder, "https://sms.example.com/send", "", "");
        SmsSender.SendResult result = sender.send("+919999999999", "code 123456");

        assertThat(result).isEqualTo(SmsSender.SendResult.SENT);
        server.verify();
    }
}
