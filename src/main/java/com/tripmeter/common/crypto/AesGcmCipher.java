package com.tripmeter.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The AES-256-GCM primitive itself, parameterized by an explicit key rather
 * than {@link EncryptionKeyHolder}'s single process-wide one. Extracted out
 * of {@link EncryptedStringConverter} (which now just delegates here using
 * the live key) so the same encrypt/decrypt logic can also drive a key
 * rotation, which inherently needs to hold two keys - the old one to decrypt
 * what's already stored, the new one to re-encrypt it - at once. See
 * {@code docs/KEY_ROTATION.md} and {@code common.crypto.tools.RotateEncryptionKeyTool}.
 */
public final class AesGcmCipher {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AesGcmCipher() {
    }

    /** Encrypts to base64({@code IV || CIPHERTEXT+TAG}) - a fresh random IV every call. */
    public static String encrypt(SecretKeySpec key, String plaintext) {
        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherText, 0, combined, iv.length, cipherText.length);

            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to encrypt value", e);
        }
    }

    /** Inverse of {@link #encrypt} - throws if {@code key} is wrong (GCM's tag check fails). */
    public static String decrypt(SecretKeySpec key, String base64Value) {
        try {
            byte[] combined = Base64.getDecoder().decode(base64Value);
            if (combined.length < GCM_IV_LENGTH_BYTES) {
                throw new IllegalStateException("Encrypted value too short to contain an IV");
            }
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            byte[] cipherText = new byte[combined.length - GCM_IV_LENGTH_BYTES];
            System.arraycopy(combined, 0, iv, 0, iv.length);
            System.arraycopy(combined, iv.length, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] plainText = cipher.doFinal(cipherText);

            return new String(plainText, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to decrypt value - wrong key, or the value is corrupt", e);
        }
    }

    public static SecretKeySpec keyFromBase64(String base64Key) {
        byte[] keyBytes = Base64.getDecoder().decode(base64Key);
        if (keyBytes.length != 32) {
            throw new IllegalStateException("Key must decode to exactly 32 bytes (AES-256), got " + keyBytes.length);
        }
        return new SecretKeySpec(keyBytes, "AES");
    }
}
