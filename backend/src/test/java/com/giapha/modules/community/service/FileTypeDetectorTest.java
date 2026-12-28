package com.giapha.modules.community.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.giapha.modules.community.service.FileTypeDetector.DetectedFileType;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FileTypeDetectorTest {

    private FileTypeDetector detector;

    @BeforeEach
    void setUp() {
        detector = new FileTypeDetector();
    }

    @Test
    void detect_validJpeg_returnsImageJpeg() throws IOException {
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(jpeg));

        assertTrue(result.isPresent());
        assertEquals("image/jpeg", result.get().mimeType());
        assertEquals("jpg", result.get().extension());
        assertTrue(result.get().image());
        assertTrue(detector.matchesDeclaredMime(result.get(), "image/jpeg"));
    }

    @Test
    void detect_validPng_returnsImagePng() throws IOException {
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(png));

        assertTrue(result.isPresent());
        assertEquals("image/png", result.get().mimeType());
        assertEquals("png", result.get().extension());
        assertTrue(result.get().image());
    }

    @Test
    void detect_validWebp_returnsImageWebp() throws IOException {
        byte[] webp = "RIFF\u0024\u0000\u0000\u0000WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(webp));

        assertTrue(result.isPresent());
        assertEquals("image/webp", result.get().mimeType());
        assertEquals("webp", result.get().extension());
    }

    @Test
    void detect_wavWithRiffHeader_isRejected() throws IOException {
        byte[] wav = "RIFF\u0024\u0000\u0000\u0000WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1);
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(wav));

        assertTrue(result.isEmpty());
    }

    @Test
    void detect_validPdf_returnsApplicationPdf() throws IOException {
        byte[] pdf = "%PDF-1.7\n1 0 obj".getBytes(StandardCharsets.US_ASCII);
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(pdf));

        assertTrue(result.isPresent());
        assertEquals("application/pdf", result.get().mimeType());
        assertEquals("pdf", result.get().extension());
        assertTrue(result.get().pdf());
        assertFalse(detector.isAllowedForPurpose(result.get(), false));
        assertTrue(detector.isAllowedForPurpose(result.get(), true));
    }

    @Test
    void detect_exeRenamedToJpg_isRejected() throws IOException {
        // Chữ ký PE/EXE của Windows bắt đầu bằng "MZ"
        byte[] fakeJpg = new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(fakeJpg));

        assertTrue(result.isEmpty());
    }

    @Test
    void detect_svgScriptPayload_isRejected() throws IOException {
        byte[] svg = "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8);
        Optional<DetectedFileType> result = detector.detect(new ByteArrayInputStream(svg));

        assertTrue(result.isEmpty());
    }

    @Test
    void detect_emptyOrShortFile_isRejected() throws IOException {
        assertTrue(detector.detect(new ByteArrayInputStream(new byte[0])).isEmpty());
        assertTrue(detector.detect(new ByteArrayInputStream(new byte[]{0x01, 0x02})).isEmpty());
    }

    @Test
    void matchesDeclaredMime_mismatch_returnsFalse() {
        DetectedFileType pdf = new DetectedFileType("application/pdf", "pdf", false);
        assertFalse(detector.matchesDeclaredMime(pdf, "image/jpeg"));
    }

    @Test
    void sanitizeOriginalName_stripsPathTraversalAndUnsafeChars() {
        assertEquals("anh-ho.jpg", detector.sanitizeOriginalName("../../etc/anh-ho.jpg", "jpg"));
        assertEquals("hop-ho.png", detector.sanitizeOriginalName("C:\\Users\\demo\\hop-ho.png", "png"));
        assertEquals("file.jpg", detector.sanitizeOriginalName("...", "jpg"));
        assertEquals("file.pdf", detector.sanitizeOriginalName(null, "pdf"));
    }

    @Test
    void sanitizeOriginalName_stripsDoubleExtensionAndBidiOverride() {
        assertEquals("vet.jpg", detector.sanitizeOriginalName("vet.jpg.exe", "jpg"));
        assertEquals("anh-gia-pha.png", detector.sanitizeOriginalName("anh\u202E-gia-pha.png.exe", "png"));
    }

    @Test
    void sanitizeOriginalName_keepsDotsThatAreNotExtensions() {
        assertEquals("25.12.2026 họp họ.jpg", detector.sanitizeOriginalName("25.12.2026 họp họ.jpg", "jpg"));
        assertEquals("Giỗ tổ v1.2.pdf", detector.sanitizeOriginalName("Giỗ tổ v1.2.pdf", "pdf"));
        assertEquals("Cụ.Tổ.Họ Lâm.png", detector.sanitizeOriginalName("Cụ.Tổ.Họ Lâm.png", "png"));
    }

    @Test
    void sanitizeOriginalName_stripsExecutableExtensionBeforeRealOne() {
        assertEquals("anh.jpg", detector.sanitizeOriginalName("anh.php.jpg", "jpg"));
        assertEquals("anh.jpg", detector.sanitizeOriginalName("anh.PHP.exe.jpg", "jpg"));
        assertEquals("vet.jpg", detector.sanitizeOriginalName("vet.exe .jpg", "jpg"));
        assertEquals("vet.jpg", detector.sanitizeOriginalName("vet.exe.", "jpg"));
    }

    @Test
    void sanitizeOriginalName_longNameWithEmoji_keepsExtensionAndValidUtf16() {
        String longEmojiName = "\uD83D\uDE00".repeat(160) + ".jpg";
        String cleaned = detector.sanitizeOriginalName(longEmojiName, "jpg");

        assertTrue(cleaned.length() <= 255);
        assertTrue(cleaned.endsWith(".jpg"));
        String stem = cleaned.substring(0, cleaned.length() - 4);
        assertFalse(Character.isHighSurrogate(stem.charAt(stem.length() - 1)));
    }
}
