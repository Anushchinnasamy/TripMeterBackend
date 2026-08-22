package com.tripmeter.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

class JsonLogEncoderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private LoggingEvent event(String message) {
        Logger logger = (Logger) LoggerFactory.getLogger("com.tripmeter.SomeService");
        LoggingEvent event = new LoggingEvent();
        event.setLoggerName(logger.getName());
        event.setLevel(Level.INFO);
        event.setMessage(message);
        event.setTimeStamp(System.currentTimeMillis());
        event.setThreadName(Thread.currentThread().getName());
        return event;
    }

    @Test
    void encodesTheCoreFieldsAsOneJsonLine() throws Exception {
        JsonLogEncoder encoder = new JsonLogEncoder();
        LoggingEvent loggingEvent = event("shift logged for rider");
        loggingEvent.setMDCPropertyMap(java.util.Map.of());
        byte[] encoded = encoder.encode(loggingEvent);
        String line = new String(encoded, StandardCharsets.UTF_8).strip();

        JsonNode json = objectMapper.readTree(line);
        assertThat(json.get("level").asText()).isEqualTo("INFO");
        assertThat(json.get("logger").asText()).isEqualTo("com.tripmeter.SomeService");
        assertThat(json.get("message").asText()).isEqualTo("shift logged for rider");
        assertThat(json.get("timestamp").asText()).isNotBlank();
    }

    @Test
    void messageIsMaskedBeforeBeingEncoded() throws Exception {
        JsonLogEncoder encoder = new JsonLogEncoder();
        LoggingEvent loggingEvent = event("login attempt: {\"password\":\"correct-horse-battery\"}");
        loggingEvent.setMDCPropertyMap(java.util.Map.of());
        byte[] encoded = encoder.encode(loggingEvent);
        String line = new String(encoded, StandardCharsets.UTF_8).strip();

        assertThat(line).doesNotContain("correct-horse-battery");
        JsonNode json = objectMapper.readTree(line);
        assertThat(json.get("message").asText()).contains("\"password\":\"***\"");
    }

    @Test
    void correlationIdFromMdcIsIncludedWhenPresent() throws Exception {
        MDC.put(CorrelationIdFilter.MDC_KEY, "req-abc-123");
        try {
            LoggingEvent event = event("some request-scoped log line");
            event.setMDCPropertyMap(MDC.getCopyOfContextMap());

            JsonLogEncoder encoder = new JsonLogEncoder();
            String line = new String(encoder.encode(event), StandardCharsets.UTF_8).strip();

            JsonNode json = objectMapper.readTree(line);
            assertThat(json.get("correlationId").asText()).isEqualTo("req-abc-123");
        } finally {
            MDC.clear();
        }
    }

    @Test
    void noCorrelationIdMeansNoFieldRatherThanNull() throws Exception {
        JsonLogEncoder encoder = new JsonLogEncoder();
        LoggingEvent event = event("startup log line before any request exists");
        event.setMDCPropertyMap(java.util.Map.of());
        String line = new String(encoder.encode(event), StandardCharsets.UTF_8).strip();

        JsonNode json = objectMapper.readTree(line);
        assertThat(json.has("correlationId")).isFalse();
    }
}
