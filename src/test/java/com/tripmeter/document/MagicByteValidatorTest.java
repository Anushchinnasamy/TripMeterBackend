package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MagicByteValidatorTest {

    @Test
    void detectsJpeg() {
        byte[] content = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00};
        assertThat(MagicByteValidator.detectMimeType(content)).isEqualTo("image/jpeg");
    }

    @Test
    void detectsPng() {
        byte[] content = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A};
        assertThat(MagicByteValidator.detectMimeType(content)).isEqualTo("image/png");
    }

    @Test
    void detectsPdf() {
        byte[] content = "%PDF-1.4 rest of file".getBytes();
        assertThat(MagicByteValidator.detectMimeType(content)).isEqualTo("application/pdf");
    }

    @Test
    void rejectsAnExecutableRenamedWithAPdfExtension() {
        // MZ header - a Windows PE executable, regardless of what it's named or declared as.
        byte[] content = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03};
        assertThat(MagicByteValidator.detectMimeType(content)).isNull();
    }

    @Test
    void rejectsEmptyOrTooShortContent() {
        assertThat(MagicByteValidator.detectMimeType(new byte[0])).isNull();
        assertThat(MagicByteValidator.detectMimeType(new byte[]{(byte) 0xFF})).isNull();
    }
}
