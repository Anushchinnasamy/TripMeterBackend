package com.tripmeter.document;

/**
 * Detects the actual file type from its content, never from the declared
 * {@code Content-Type} header or the filename extension - a renamed
 * {@code .exe} must be rejected regardless of what it claims to be.
 */
public final class MagicByteValidator {

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47};
    private static final byte[] PDF_MAGIC = {0x25, 0x50, 0x44, 0x46};

    private MagicByteValidator() {
    }

    /** Returns the detected MIME type, or {@code null} if the content matches none of the allowed types. */
    public static String detectMimeType(byte[] content) {
        if (startsWith(content, JPEG_MAGIC)) {
            return "image/jpeg";
        }
        if (startsWith(content, PNG_MAGIC)) {
            return "image/png";
        }
        if (startsWith(content, PDF_MAGIC)) {
            return "application/pdf";
        }
        return null;
    }

    private static boolean startsWith(byte[] content, byte[] magic) {
        if (content.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (content[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }
}
