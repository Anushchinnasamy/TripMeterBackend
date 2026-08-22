package com.tripmeter.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EncryptedStringConverterTest {

    private static final EncryptedStringConverter CONVERTER = new EncryptedStringConverter();

    @BeforeAll
    static void initKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        new EncryptionKeyHolder(Base64.getEncoder().encodeToString(key));
    }

    @Test
    void roundTripsPlaintext() {
        String plaintext = "DL14 20190012345";

        String ciphertext = CONVERTER.convertToDatabaseColumn(plaintext);
        String decrypted = CONVERTER.convertToEntityAttribute(ciphertext);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void sameValueProducesDifferentCiphertextEachTime() {
        String plaintext = "TN11AB1234";

        String first = CONVERTER.convertToDatabaseColumn(plaintext);
        String second = CONVERTER.convertToDatabaseColumn(plaintext);

        assertThat(first).isNotEqualTo(second);
        assertThat(CONVERTER.convertToEntityAttribute(first)).isEqualTo(plaintext);
        assertThat(CONVERTER.convertToEntityAttribute(second)).isEqualTo(plaintext);
    }

    @Test
    void nullPassesThrough() {
        assertThat(CONVERTER.convertToDatabaseColumn(null)).isNull();
        assertThat(CONVERTER.convertToEntityAttribute(null)).isNull();
    }
}
