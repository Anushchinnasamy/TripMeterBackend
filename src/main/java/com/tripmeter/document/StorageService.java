package com.tripmeter.document;

import java.net.URL;
import java.time.Duration;

/**
 * Document storage boundary (Cloudflare R2 via the S3-compatible SDK in
 * prod). Never Postgres, never the local filesystem - Render's free web
 * service disk is ephemeral and vanishes on every restart.
 */
public interface StorageService {

    void upload(String key, byte[] content, String contentType);

    URL presignedGet(String key, Duration ttl);

    void delete(String key);
}
