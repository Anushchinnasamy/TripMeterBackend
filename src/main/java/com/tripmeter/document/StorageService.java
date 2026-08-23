package com.tripmeter.document;

import java.net.URL;
import java.time.Duration;

/**
 * Document storage boundary. Backed by {@link LocalDiskStorageService} -
 * never Postgres. Local disk doesn't survive a redeploy on most free-tier
 * hosts (e.g. Render's free web service disk is ephemeral); this interface
 * exists specifically so that can be swapped for an object store again
 * without touching any caller.
 */
public interface StorageService {

    void upload(String key, byte[] content, String contentType);

    URL presignedGet(String key, Duration ttl);

    void delete(String key);
}
