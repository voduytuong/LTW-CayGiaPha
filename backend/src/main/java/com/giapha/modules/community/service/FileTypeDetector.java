package com.giapha.modules.community.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Xác định định dạng thực tế của tệp tải lên dựa trên các byte đầu (magic bytes)
 * nhằm chặn tệp giả mạo đuôi (ví dụ .exe đổi tên thành .jpg) theo NFR-20.
 */
@Component
public class FileTypeDetector {

    private static final int HEADER_BUFFER_SIZE = 16;
    private static final int MAX_FILENAME_LENGTH = 255;

    /** Đuôi tệp hay gặp, dùng để nhận ra đuôi kép. Dấu chấm khác trong tên (ngày tháng, phiên bản) được giữ. */
    private static final Set<String> KNOWN_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "pdf",
            "exe", "com", "bat", "cmd", "msi", "scr", "ps1", "vbs", "js", "jar", "sh",
            "php", "phtml", "jsp", "asp", "aspx", "htm", "html", "xml", "zip", "rar", "7z"
    );

    private static final Set<String> ALLOWED_IMAGE_MIMES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private static final Set<String> ALLOWED_PDF_MIMES = Set.of(
            "application/pdf"
    );

    /**
     * Kết quả nhận diện định dạng tệp hợp lệ.
     */
    public record DetectedFileType(String mimeType, String extension, boolean image) {
        public boolean pdf() {
            return "application/pdf".equals(mimeType);
        }
    }

    /**
     * Đọc các byte đầu của luồng dữ liệu và trả về định dạng thật nếu thuộc nhóm được phép
     * (JPG, PNG, WEBP, PDF). Trả về {@link Optional#empty()} nếu tệp rỗng hoặc không hợp lệ.
     * Lưu ý: người gọi phải mở lại luồng mới từ MultipartFile khi lưu tệp xuống ổ đĩa.
     */
    public Optional<DetectedFileType> detect(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return Optional.empty();
        }
        byte[] header = new byte[HEADER_BUFFER_SIZE];
        int bytesRead = readFully(inputStream, header);
        return detect(header, bytesRead);
    }

    /**
     * Nhận diện định dạng thật từ mảng byte đầu của tệp.
     */
    public Optional<DetectedFileType> detect(byte[] header, int length) {
        if (header == null || length < 4) {
            return Optional.empty();
        }
        if (isJpeg(header, length)) {
            return Optional.of(new DetectedFileType("image/jpeg", "jpg", true));
        }
        if (isPng(header, length)) {
            return Optional.of(new DetectedFileType("image/png", "png", true));
        }
        if (isWebp(header, length)) {
            return Optional.of(new DetectedFileType("image/webp", "webp", true));
        }
        if (isPdf(header, length)) {
            return Optional.of(new DetectedFileType("application/pdf", "pdf", false));
        }
        return Optional.empty();
    }

    /**
     * Kiểm tra MIME do trình duyệt khai báo (nếu có) có khớp định dạng thật không.
     * Bỏ qua tham số charset nếu xuất hiện trong Content-Type.
     */
    public boolean matchesDeclaredMime(DetectedFileType detected, String declaredMimeType) {
        if (detected == null) {
            return false;
        }
        if (declaredMimeType == null || declaredMimeType.isBlank()) {
            return true;
        }
        String normalized = declaredMimeType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(normalized) && "image/jpeg".equals(detected.mimeType())) {
            return true;
        }
        return detected.mimeType().equals(normalized);
    }

    /**
     * Kiểm tra định dạng nhận diện có nằm trong danh sách cho phép cho ảnh hay PDF không.
     */
    public boolean isAllowedForPurpose(DetectedFileType detected, boolean allowPdf) {
        if (detected == null) {
            return false;
        }
        if (ALLOWED_IMAGE_MIMES.contains(detected.mimeType())) {
            return true;
        }
        return allowPdf && ALLOWED_PDF_MIMES.contains(detected.mimeType());
    }

    /**
     * Làm sạch tên tệp gốc để lưu metadata hiển thị:
     * - Chặn path traversal, ký tự điều khiển và ký tự định dạng ẩn Unicode (kể cả U+202E).
     * - Bỏ đuôi cũ (kể cả đuôi kép như vet.jpg.exe) và gắn đuôi theo định dạng thật.
     * - Giữ dấu chấm không thuộc đuôi tệp, ví dụ "25.12.2026 họp họ.jpg".
     * - Cắt phần tên an toàn theo ranh giới ký tự Unicode trước khi gắn đuôi để không quá 255 ký tự.
     */
    public String sanitizeOriginalName(String originalName, String detectedExtension) {
        String ext = normalizeExtension(detectedExtension);
        String suffix = ext.isEmpty() ? "" : "." + ext;
        if (originalName == null || originalName.isBlank()) {
            return "file" + suffix;
        }

        // Chỉ giữ tên tệp sau dấu '/' hoặc '\' cuối cùng
        String base = originalName.replace('\\', '/');
        int lastSlash = base.lastIndexOf('/');
        if (lastSlash >= 0) {
            base = base.substring(lastSlash + 1);
        }

        // Loại bỏ ký tự điều khiển (\p{Cc}), ký tự định dạng ẩn Unicode (\p{Cf} gồm U+202E) và ký tự cấm
        String cleaned = base.replaceAll("[\\p{Cc}\\p{Cf}<>:\"|?*]", "").trim();
        while (cleaned.startsWith(".")) {
            cleaned = cleaned.substring(1).trim();
        }

        String stem = dropExtensions(cleaned);
        if (stem.isEmpty()) {
            stem = "file";
        }

        // Cắt phần tên trước khi gắn đuôi, tránh cắt đôi surrogate pair (emoji)
        int maxStemLength = Math.max(1, MAX_FILENAME_LENGTH - suffix.length());
        stem = truncateSafely(stem, maxStemLength);
        return stem + suffix;
    }

    /** Bỏ đuôi cuối cùng và mọi đuôi đã biết đứng ngay trước nó: vet.jpg.exe thành vet. */
    private String dropExtensions(String name) {
        String stem = name;
        boolean lastExtension = true;
        while (true) {
            stem = stem.replaceFirst("[\\s.]+$", "");
            int dot = stem.lastIndexOf('.');
            String extension = stem.substring(dot + 1).toLowerCase(Locale.ROOT);
            boolean isExtension = lastExtension
                    ? extension.matches("[a-z][a-z0-9]*") || KNOWN_EXTENSIONS.contains(extension)
                    : KNOWN_EXTENSIONS.contains(extension);
            if (dot < 0 || !isExtension) {
                return stem;
            }
            stem = stem.substring(0, dot);
            lastExtension = false;
        }
    }

    private String normalizeExtension(String extension) {
        if (extension == null) {
            return "";
        }
        return extension.replaceAll("[^a-zA-Z0-9]", "").toLowerCase(Locale.ROOT);
    }

    private String truncateSafely(String value, int maxChars) {
        if (value.length() <= maxChars) {
            return value;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }

    private int readFully(InputStream in, byte[] buffer) throws IOException {
        int total = 0;
        while (total < buffer.length) {
            int n = in.read(buffer, total, buffer.length - total);
            if (n < 0) {
                break;
            }
            total += n;
        }
        return total;
    }

    private boolean isJpeg(byte[] b, int len) {
        return len >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private boolean isPng(byte[] b, int len) {
        return len >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private boolean isWebp(byte[] b, int len) {
        if (len < 12) {
            return false;
        }
        String riff = new String(b, 0, 4, StandardCharsets.US_ASCII);
        String webp = new String(b, 8, 4, StandardCharsets.US_ASCII);
        return "RIFF".equals(riff) && "WEBP".equals(webp);
    }

    private boolean isPdf(byte[] b, int len) {
        if (len < 5) {
            return false;
        }
        String sig = new String(b, 0, 5, StandardCharsets.US_ASCII);
        return "%PDF-".equals(sig);
    }
}
