package com.tripmeter.document;

import com.tripmeter.common.BusinessException;
import com.tripmeter.common.ErrorCode;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Stores documents on local disk rather than a cloud object store. The
 * actual disk I/O and URL-signing lives in {@link LocalDocumentStore} - a
 * separate, non-{@code StorageService} bean, deliberately, so that mocking
 * this interface in tests (see {@code DocumentIntegrationTest}) doesn't
 * also remove the store {@link LocalFileController} depends on.
 *
 * <p><strong>Not durable across redeploys on most free-tier hosts</strong>
 * (e.g. Render's free web service disk is ephemeral - wiped on every
 * restart/redeploy). Fine for a single long-lived instance with a real
 * volume; if that constraint changes, swap this back out for a
 * {@code StorageService} backed by an object store instead of trying to
 * make local disk durable.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalDiskStorageService implements StorageService {

    private final LocalDocumentStore store;

    @Override
    public void upload(String key, byte[] content, String contentType) {
        try {
            store.write(key, content, contentType);
        } catch (IOException e) {
            log.error("Local disk upload failed for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to store document");
        }
    }

    @Override
    public URL presignedGet(String key, Duration ttl) {
        long expiresAt = Instant.now().plus(ttl).getEpochSecond();
        String signature = store.sign(key, expiresAt);
        String encodedKey = URLEncoder.encode(key, StandardCharsets.UTF_8);
        try {
            return new URL(store.getPublicBaseUrl() + "/api/v1/files/local?key=" + encodedKey
                    + "&exp=" + expiresAt + "&sig=" + signature);
        } catch (MalformedURLException e) {
            log.error("Failed to build local file URL for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to generate download link");
        }
    }

    @Override
    public void delete(String key) {
        try {
            store.deleteIfExists(key);
        } catch (IOException e) {
            log.error("Local disk delete failed for key {}", key, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "Failed to delete stored document - it has not been removed from your account");
        }
    }
}
