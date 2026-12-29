package com.giapha.modules.community.service;

import com.giapha.common.config.StorageProperties;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Lưu và đọc tệp vật lý ngoài webroot bằng tên UUID (NFR-20).
 * Luôn chuẩn hóa và kiểm tra đường dẫn nằm trong thư mục gốc để chặn path traversal.
 */
@Component
public class MediaStorage {

    private final Path root;

    @Autowired
    public MediaStorage(StorageProperties properties) {
        this(properties.uploadsDir());
    }

    MediaStorage(Path uploadsDir) {
        this.root = uploadsDir.toAbsolutePath().normalize();
    }

    /** Ghi luồng dữ liệu xuống ổ đĩa bằng tên UUID + đuôi định dạng thật, trả về storageKey. */
    public String store(InputStream inputStream, String extension) {
        if (extension == null || !extension.matches("[a-z0-9]+")) {
            throw new ApiException(ErrorCode.FILE_002);
        }
        String storageKey = UUID.randomUUID() + "." + extension;
        Path target = resolveSafe(storageKey);
        try {
            Files.createDirectories(root);
            Files.copy(inputStream, target);
            return storageKey;
        } catch (IOException ex) {
            deleteQuietly(storageKey);
            throw new ApiException(ErrorCode.SERVER_001);
        }
    }

    /** Đọc tệp theo storageKey đã lưu trong cơ sở dữ liệu. */
    public Resource loadAsResource(String storageKey) {
        Path target = resolveSafe(storageKey);
        if (!Files.isRegularFile(target) || !Files.isReadable(target)) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        return new FileSystemResource(target);
    }

    /** Dọn tệp vật lý khi lưu bản ghi thất bại hoặc dọn dữ liệu kiểm thử. */
    public void deleteQuietly(String storageKey) {
        if (!isSafeKey(storageKey)) {
            return;
        }
        try {
            Path target = root.resolve(storageKey).normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // Bỏ qua lỗi dọn tệp phụ trợ
        }
    }

    private Path resolveSafe(String storageKey) {
        if (!isSafeKey(storageKey)) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        Path target = root.resolve(storageKey).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        return target;
    }

    private static boolean isSafeKey(String storageKey) {
        return storageKey != null
                && !storageKey.isBlank()
                && !storageKey.contains("/")
                && !storageKey.contains("\\")
                && !storageKey.contains("..");
    }
}
