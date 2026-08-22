package com.tripmeter.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ExifStripperTest {

    @Test
    void stripsAnEmbeddedExifSegmentFromAJpeg() throws IOException {
        byte[] withExif = jpegWithFakeExifSegment();
        // Sanity: the fixture actually contains what we think it does, and still decodes.
        assertThat(new String(withExif, StandardCharsets.ISO_8859_1)).contains("Exif");
        assertThat(ImageIO.read(new ByteArrayInputStream(withExif))).isNotNull();

        byte[] stripped = ExifStripper.stripIfImage(withExif, "image/jpeg");

        assertThat(new String(stripped, StandardCharsets.ISO_8859_1)).doesNotContain("Exif");
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(stripped));
        assertThat(result).isNotNull();
        assertThat(result.getWidth()).isEqualTo(4);
        assertThat(result.getHeight()).isEqualTo(4);
    }

    @Test
    void leavesNonImageContentUntouched() {
        byte[] pdfLike = "%PDF-1.4 not really a pdf but not an image either".getBytes(StandardCharsets.UTF_8);
        assertThat(ExifStripper.stripIfImage(pdfLike, "application/pdf")).isEqualTo(pdfLike);
    }

    @Test
    void roundTripsAPngWithoutError() throws IOException {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baseline = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baseline);

        byte[] result = ExifStripper.stripIfImage(baseline.toByteArray(), "image/png");

        assertThat(ImageIO.read(new ByteArrayInputStream(result))).isNotNull();
    }

    /** A real baseline JPEG with a hand-built, minimal-but-valid Exif APP1 segment spliced in after the SOI marker. */
    private static byte[] jpegWithFakeExifSegment() throws IOException {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baseline = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baseline);
        byte[] baselineBytes = baseline.toByteArray();

        byte[] exifPayload = buildMinimalExifPayload();
        int segmentLength = exifPayload.length + 2; // includes the 2-byte length field itself

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(baselineBytes, 0, 2); // SOI (FF D8)
        out.write(0xFF);
        out.write(0xE1); // APP1 marker
        out.write((segmentLength >> 8) & 0xFF);
        out.write(segmentLength & 0xFF);
        out.write(exifPayload);
        out.write(baselineBytes, 2, baselineBytes.length - 2); // rest of the original JPEG
        return out.toByteArray();
    }

    private static byte[] buildMinimalExifPayload() {
        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        payload.writeBytes("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        payload.writeBytes(new byte[]{'I', 'I', 0x2A, 0x00}); // little-endian TIFF header, magic 42
        payload.writeBytes(new byte[]{0x08, 0x00, 0x00, 0x00}); // IFD0 offset = 8
        payload.writeBytes(new byte[]{0x00, 0x00}); // IFD0 entry count = 0
        payload.writeBytes(new byte[]{0x00, 0x00, 0x00, 0x00}); // next IFD offset = 0 (none)
        return payload.toByteArray();
    }
}
