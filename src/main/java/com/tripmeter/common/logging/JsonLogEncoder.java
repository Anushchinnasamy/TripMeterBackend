package com.tripmeter.common.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.encoder.EncoderBase;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One JSON object per line - easy for a log aggregator to parse, unlike a
 * hand-formatted pattern string. Hand-rolled rather than pulling in
 * logstash-logback-encoder: this project already depends on Jackson
 * transitively (spring-boot-starter-web), so a small encoder built on it is
 * one dependency lighter and one fewer version-compatibility risk against
 * whichever Logback version Spring Boot's parent POM happens to pin.
 *
 * <p>Every message and every exception's formatted stack trace passes
 * through {@link LogMasker} before being written - the whole reason this is
 * a bespoke encoder rather than {@code PatternLayoutEncoder} with a JSON-ish
 * pattern, which has no hook to redact content at all.
 */
public class JsonLogEncoder extends EncoderBase<ILoggingEvent> {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Override
    public byte[] headerBytes() {
        return new byte[0];
    }

    @Override
    public byte[] encode(ILoggingEvent event) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("timestamp", Instant.ofEpochMilli(event.getTimeStamp()).toString());
        fields.put("level", event.getLevel().toString());
        fields.put("logger", event.getLoggerName());
        fields.put("thread", event.getThreadName());
        fields.put("message", LogMasker.mask(event.getFormattedMessage()));

        String correlationId = event.getMDCPropertyMap().get(CorrelationIdFilter.MDC_KEY);
        if (correlationId != null) {
            fields.put("correlationId", correlationId);
        }

        IThrowableProxy throwableProxy = event.getThrowableProxy();
        if (throwableProxy != null) {
            fields.put("exception", LogMasker.mask(ThrowableProxyUtil.asString(throwableProxy)));
        }

        try {
            return (OBJECT_MAPPER.writeValueAsString(fields) + System.lineSeparator())
                    .getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            return ("{\"level\":\"ERROR\",\"message\":\"failed to encode log event\"}" + System.lineSeparator())
                    .getBytes(StandardCharsets.UTF_8);
        }
    }

    @Override
    public byte[] footerBytes() {
        return new byte[0];
    }
}
