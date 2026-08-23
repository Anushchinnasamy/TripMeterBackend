package com.tripmeter.common.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM column encryption. A fresh random IV is generated per value by
 * {@link AesGcmCipher} (which holds the actual cipher logic - extracted out
 * so a key rotation can also use it, parameterized by an explicit key rather
 * than this class's single process-wide one). The key is injected once at
 * startup by {@link EncryptionKeyHolder} from the {@code TRIPMETER_ENCRYPTION_KEY}
 * env var - never from the repo, never from application.yml directly, never
 * rotated without a re-encryption pass (rotating it silently makes every
 * encrypted column unreadable - see {@code docs/KEY_ROTATION.md}).
 *
 * <p>Not autowired: JPA instantiates {@code AttributeConverter}s itself, so the
 * key is threaded through a static holder rather than constructor injection.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute == null ? null : AesGcmCipher.encrypt(EncryptionKeyHolder.secretKey(), attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return dbData == null ? null : AesGcmCipher.decrypt(EncryptionKeyHolder.secretKey(), dbData);
    }

    static SecretKeySpec buildKey(byte[] keyBytes) {
        return new SecretKeySpec(keyBytes, "AES");
    }
}
