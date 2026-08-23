package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripmeter.common.BusinessException;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalDocumentStoreTest {

    private LocalDocumentStore store(Path tempDir) {
        return new LocalDocumentStore(tempDir.toString(), "http://localhost:8080", "test-signing-secret");
    }

    @Test
    void writeThenReadRoundTripsBytesAndContentType(@TempDir Path tempDir) throws IOException {
        LocalDocumentStore store = store(tempDir);
        store.write("riders/r1/INSURANCE/doc1", "hello".getBytes(), "image/jpeg");

        assertThat(store.read("riders/r1/INSURANCE/doc1")).isEqualTo("hello".getBytes());
        assertThat(store.contentType("riders/r1/INSURANCE/doc1")).isEqualTo("image/jpeg");
    }

    @Test
    void signThenVerifySucceedsBeforeExpiry(@TempDir Path tempDir) {
        LocalDocumentStore store = store(tempDir);
        long expiresAt = System.currentTimeMillis() / 1000 + 300;
        String signature = store.sign("riders/r1/RC/doc2", expiresAt);

        assertThat(store.verify("riders/r1/RC/doc2", expiresAt, signature)).isTrue();
    }

    @Test
    void verifyRejectsAnExpiredSignature(@TempDir Path tempDir) {
        LocalDocumentStore store = store(tempDir);
        long expiresAt = System.currentTimeMillis() / 1000 - 1;
        String signature = store.sign("riders/r1/RC/doc3", expiresAt);

        assertThat(store.verify("riders/r1/RC/doc3", expiresAt, signature)).isFalse();
    }

    @Test
    void verifyRejectsATamperedSignature(@TempDir Path tempDir) {
        LocalDocumentStore store = store(tempDir);
        long expiresAt = System.currentTimeMillis() / 1000 + 300;
        String signature = store.sign("riders/r1/RC/doc4", expiresAt);

        assertThat(store.verify("riders/r1/RC/doc4", expiresAt, signature + "x")).isFalse();
    }

    @Test
    void deleteIfExistsRemovesTheFileAndItsContentTypeSidecar(@TempDir Path tempDir) throws IOException {
        LocalDocumentStore store = store(tempDir);
        store.write("riders/r1/OTHER/doc5", "x".getBytes(), "application/pdf");

        store.deleteIfExists("riders/r1/OTHER/doc5");

        assertThatThrownBy(() -> store.read("riders/r1/OTHER/doc5")).isInstanceOf(IOException.class);
    }

    @Test
    void deleteIfExistsOfANeverWrittenKeyIsANoOp(@TempDir Path tempDir) throws IOException {
        store(tempDir).deleteIfExists("riders/r1/OTHER/never-existed");
    }

    @Test
    void writeRejectsAKeyThatEscapesTheRootDirectory(@TempDir Path tempDir) {
        LocalDocumentStore store = store(tempDir);
        assertThatThrownBy(() -> store.write("../../etc/passwd", "x".getBytes(), "text/plain"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void constructsCleanlyWithAGenuinelyBlankSigningKey(@TempDir Path tempDir) {
        LocalDocumentStore store = new LocalDocumentStore(tempDir.toString(), "http://localhost:8080", "");
        long expiresAt = System.currentTimeMillis() / 1000 + 300;
        String signature = store.sign("riders/r1/OTHER/doc6", expiresAt);

        assertThat(store.verify("riders/r1/OTHER/doc6", expiresAt, signature)).isTrue();
    }
}
