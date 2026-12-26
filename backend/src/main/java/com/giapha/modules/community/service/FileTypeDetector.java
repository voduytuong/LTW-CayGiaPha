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
     * Làm sạch tên tệp gốc để lưu metadata hiển thị, chặn ký tự điều hướng thư mục (path traversal).
     */
    public String sanitizeOriginalName(String originalName, String fallbackExtension) {
        if (originalName == null || originalName.isBlank()) {
            return "file." + fallbackExtension;
        }
        // Chỉ giữ tên tệp sau dấu '/' hoặc '\' cuối cùng
        String base = originalName.replace('\\', '/');
        int lastSlash = base.lastIndexOf('/');
        if (lastSlash >= 0) {
            base = base.substring(lastSlash + 1);
        }
        // Loại bỏ ký tự điều khiển và ký tự không an toàn
        String cleaned = base.replaceAll("[\\p{Cntrl}<>:\"|?*]", "").trim();
        while (cleaned.startsWith(".")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.isEmpty()) {
            return "file." + fallbackExtension;
        }
        if (cleaned.length() > 255) {
            cleaned = cleaned.substring(0, 255);
        }
        return cleaned;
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
