package com.tripmeter.document;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * A photo of a licence taken at home carries GPS coordinates in its EXIF
 * data. Decoding to a {@link BufferedImage} and re-encoding drops all
 * metadata (EXIF, GPS, ICC profiles) by construction - {@code BufferedImage}
 * only ever carries pixel data, never metadata - so this is a stripped copy,
 * not a redacted one.
 */
public final class ExifStripper {

    private ExifStripper() {
    }

    /** No-op for non-image content (e.g. PDFs). */
    public static byte[] stripIfImage(byte[] content, String mimeType) {
        String formatName = switch (mimeType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            default -> null;
        };
        if (formatName == null) {
            return content;
        }

        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            if (image == null) {
                throw new IllegalStateException("Could not decode image content");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, formatName, out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to strip image metadata", e);
        }
    }
}
