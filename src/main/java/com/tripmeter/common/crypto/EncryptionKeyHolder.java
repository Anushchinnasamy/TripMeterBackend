package com.tripmeter.common.crypto;

import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Reads {@code tripmeter.encryption.key} (backed by the {@code TRIPMETER_ENCRYPTION_KEY}
 * env var: base64, 32 bytes) once at startup and hands it to
 * {@link EncryptedStringConverter}, which JPA instantiates outside the Spring
 * container and so cannot receive it by normal injection.
 */
@Component
public class EncryptionKeyHolder {

    private static volatile SecretKeySpec KEY;

    public EncryptionKeyHolder(@Value("${tripmeter.encryption.key}") String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException("TRIPMETER_ENCRYPTION_KEY is not configured");
        }
        byte[] keyBytes = Base64.getDecoder().decode(base64Key);
        if (keyBytes.length != 32) {
            throw new IllegalStateException("TRIPMETER_ENCRYPTION_KEY must decode to exactly 32 bytes (AES-256), got " + keyBytes.length);
        }
        KEY = EncryptedStringConverter.buildKey(keyBytes);
    }

    static SecretKeySpec secretKey() {
        SecretKeySpec key = KEY;
        if (key == null) {
            throw new IllegalStateException("Encryption key not initialised - EncryptionKeyHolder has not run yet");
        }
        return key;
    }
}
