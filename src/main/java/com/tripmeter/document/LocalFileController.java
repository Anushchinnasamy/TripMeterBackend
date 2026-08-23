package com.tripmeter.document;

import io.swagger.v3.oas.annotations.Hidden;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The serving side of {@link LocalDiskStorageService}'s hand-rolled
 * presigned URL - deliberately outside JWT auth (see SecurityConfig's
 * permitAll list): a real presigned URL is meant to be handed to a client
 * and fetched directly, not re-authenticated. The signature+expiry check
 * here is what stands in for R2/S3's own presigned-URL verification.
 *
 * <p>Depends on {@link LocalDocumentStore} directly, not on
 * {@code StorageService}/{@code LocalDiskStorageService} - see
 * {@code LocalDocumentStore}'s own javadoc for why that distinction matters.
 */
@Hidden
@Slf4j
@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
public class LocalFileController {

    private final LocalDocumentStore store;

    @GetMapping("/local")
    public ResponseEntity<byte[]> get(
            @RequestParam String key, @RequestParam long exp, @RequestParam String sig) {
        if (!store.verify(key, exp, sig)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        try {
            byte[] content = store.read(key);
            MediaType contentType = MediaType.parseMediaType(store.contentType(key));
            return ResponseEntity.ok().contentType(contentType).body(content);
        } catch (IOException e) {
            log.warn("Local file read failed for key {}", key, e);
            return ResponseEntity.notFound().build();
        }
    }
}
