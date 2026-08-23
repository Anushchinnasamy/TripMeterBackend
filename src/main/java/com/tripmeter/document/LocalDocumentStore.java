package com.tripmeter.document;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The actual disk I/O and URL-signing engine behind {@link LocalDiskStorageService}
 * - deliberately its own bean, <strong>not</strong> a {@code StorageService}
 * itself. {@link LocalFileController} depends on this class directly rather
 * than on {@code LocalDiskStorageService}/{@code StorageService}: mocking
 * the {@code StorageService} interface (this project's established pattern
 * for the storage boundary in tests - see {@code DocumentIntegrationTest})
 * replaces every bean assignable to it, which would silently take
 * {@code LocalDiskStorageService} out of the context too if the controller
 * depended on it instead of on this separate, non-{@code StorageService}
 * bean.
 */
@Component
class LocalDocumentStore {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    // A genuinely blank signing-key config must not crash the whole
    // application at startup (the same class of bug the old R2 StorageConfig
    // had to guard against for blank credentials) - it should only make
    // signed URLs unverifiable.
    private static final String UNCONFIGURED_PLACEHOLDER = "local-storage-signing-key-not-configured";

    private final Path rootDir;
    @Getter
    private final String publicBaseUrl;
    private final SecretKeySpec signingKey;

    LocalDocumentStore(
            @Value("${tripmeter.storage.local-dir}") String localDir,
            @Value("${tripmeter.storage.public-base-url}") String publicBaseUrl,
            @Value("${tripmeter.storage.signing-key}") String signingKey) {
        this.rootDir = Path.of(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootDir);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create local document storage directory: " + rootDir, e);
        }
        this.publicBaseUrl = publicBaseUrl;
        String key = (signingKey == null || signingKey.isBlank()) ? UNCONFIGURED_PLACEHOLDER : signingKey;
        this.signingKey = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
    }

    void write(String key, byte[] content, String contentType) throws IOException {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        Files.write(target, content);
        Files.writeString(contentTypeSidecar(target), contentType);
    }

    void deleteIfExists(String key) throws IOException {
        Path target = resolve(key);
        Files.deleteIfExists(target);
        Files.deleteIfExists(contentTypeSidecar(target));
    }

    byte[] read(String key) throws IOException {
        return Files.readAllBytes(resolve(key));
    }

    String contentType(String key) throws IOException {
        Path sidecar = contentTypeSidecar(resolve(key));
        return Files.exists(sidecar) ? Files.readString(sidecar) : "application/octet-stream";
    }

    String sign(String key, long expiresAt) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(signingKey);
            byte[] raw = mac.doFinal((key + ":" + expiresAt).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC signing failed", e);
        }
    }

    boolean verify(String key, long expiresAt, String signature) {
        if (Instant.now().getEpochSecond() > expiresAt) {
            return false;
        }
        byte[] expected = sign(key, expiresAt).getBytes(StandardCharsets.UTF_8);
        byte[] actual = signature.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    private Path contentTypeSidecar(Path filePath) {
        return filePath.resolveSibling(filePath.getFileName() + ".contenttype");
    }

    private Path resolve(String key) {
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid document key");
        }
        return resolved;
    }
}
