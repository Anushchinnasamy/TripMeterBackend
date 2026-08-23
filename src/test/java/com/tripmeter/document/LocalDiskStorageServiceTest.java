package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmeter.common.BusinessException;
import java.io.IOException;
import java.net.URL;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LocalDiskStorageServiceTest {

    private final LocalDocumentStore store = mock(LocalDocumentStore.class);
    private final LocalDiskStorageService storageService = new LocalDiskStorageService(store);

    @Test
    void uploadDelegatesToTheStore() throws IOException {
        byte[] content = "hello".getBytes();
        storageService.upload("key1", content, "image/jpeg");

        verify(store).write("key1", content, "image/jpeg");
    }

    @Test
    void uploadWrapsAnIoExceptionAsABusinessException() throws IOException {
        doThrow(new IOException("disk full")).when(store).write(anyString(), org.mockito.ArgumentMatchers.any(), anyString());

        assertThatThrownBy(() -> storageService.upload("key1", "x".getBytes(), "image/jpeg"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void presignedGetBuildsAUrlFromTheStoresSignatureAndBaseUrl() {
        when(store.getPublicBaseUrl()).thenReturn("https://api.example.com");
        when(store.sign(eq("key1"), anyLong())).thenReturn("fake-signature");

        URL url = storageService.presignedGet("key1", Duration.ofMinutes(5));

        assertThat(url.toString())
                .startsWith("https://api.example.com/api/v1/files/local?key=key1&exp=")
                .contains("&sig=fake-signature");
    }

    @Test
    void deleteDelegatesToTheStore() throws IOException {
        storageService.delete("key1");

        verify(store).deleteIfExists("key1");
    }

    @Test
    void deleteWrapsAnIoExceptionAsABusinessException() throws IOException {
        doThrow(new IOException("permission denied")).when(store).deleteIfExists(anyString());

        assertThatThrownBy(() -> storageService.delete("key1")).isInstanceOf(BusinessException.class);
    }
}
