package com.tripmeter.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class AesGcmCipherTest {

    private SecretKeySpec randomKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SecretKeySpec(bytes, "AES");
    }

    @Test
    void encryptThenDecryptReturnsTheOriginalValue() {
        SecretKeySpec key = randomKey();
        String encrypted = AesGcmCipher.encrypt(key, "DL1420190012345");

        assertThat(AesGcmCipher.decrypt(key, encrypted)).isEqualTo("DL1420190012345");
    }

    @Test
    void encryptingTheSameValueTwiceProducesDifferentCiphertext() {
        SecretKeySpec key = randomKey();

        String first = AesGcmCipher.encrypt(key, "9876543210");
        String second = AesGcmCipher.encrypt(key, "9876543210");

        assertThat(first).isNotEqualTo(second);
        assertThat(AesGcmCipher.decrypt(key, first)).isEqualTo("9876543210");
        assertThat(AesGcmCipher.decrypt(key, second)).isEqualTo("9876543210");
    }

    @Test
    void decryptingWithTheWrongKeyFails() {
        SecretKeySpec correctKey = randomKey();
        SecretKeySpec wrongKey = randomKey();
        String encrypted = AesGcmCipher.encrypt(correctKey, "TN11AB1234");

        assertThatThrownBy(() -> AesGcmCipher.decrypt(wrongKey, encrypted))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void keyFromBase64RejectsAnythingOtherThanExactly32Bytes() {
        String tooShort = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> AesGcmCipher.keyFromBase64(tooShort))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void keyFromBase64AcceptsExactly32Bytes() {
        String exact = Base64.getEncoder().encodeToString(new byte[32]);

        assertThat(AesGcmCipher.keyFromBase64(exact)).isNotNull();
    }
}
