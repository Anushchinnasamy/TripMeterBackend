package com.tripmeter.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogMaskerTest {

    @Test
    void bearerJwtIsMasked() {
        String message = "Authorization header: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.dGVzdHNpZ25hdHVyZQ";
        String masked = LogMasker.mask(message);

        assertThat(masked).isEqualTo("Authorization header: Bearer ***");
        assertThat(masked).doesNotContain("eyJhbGciOiJIUzI1NiJ9");
    }

    @Test
    void jsonPasswordFieldIsMasked() {
        String message = "Request body: {\"email\":\"rider@example.com\",\"password\":\"correct-horse-battery\"}";
        String masked = LogMasker.mask(message);

        assertThat(masked).contains("\"password\":\"***\"");
        assertThat(masked).doesNotContain("correct-horse-battery");
    }

    @Test
    void jsonSecretAndTokenFieldsAreMaskedCaseInsensitively() {
        String message = "{\"refreshToken\":\"abc123\",\"ApiKey\":\"top-secret\"}";
        String masked = LogMasker.mask(message);

        assertThat(masked).doesNotContain("abc123").doesNotContain("top-secret");
    }

    @Test
    void emailIsPartiallyMaskedKeepingOnlyTheFirstCharacter() {
        String masked = LogMasker.mask("contact rider at anush.rider@example.com for details");

        assertThat(masked).contains("a***@example.com");
        assertThat(masked).doesNotContain("anush.rider@example.com");
    }

    @Test
    void indianMobileNumberIsMasked() {
        String masked = LogMasker.mask("rider phone is 9876543210, called them");

        assertThat(masked).doesNotContain("9876543210");
        assertThat(masked).contains("***");
    }

    @Test
    void indianMobileNumberWithCountryCodeIsMaskedKeepingThePrefix() {
        String masked = LogMasker.mask("rider phone is +919876543210 today");

        assertThat(masked).contains("+91***");
        assertThat(masked).doesNotContain("9876543210");
    }

    @Test
    void ordinaryMessageWithNoSecretsIsUnchanged() {
        String message = "Document 304f9f44-1e11-4ee1-a85c-a9ec793441e1 expiry reminder due (window: 7 days)";

        assertThat(LogMasker.mask(message)).isEqualTo(message);
    }

    @Test
    void nullMessageReturnsNull() {
        assertThat(LogMasker.mask(null)).isNull();
    }
}
