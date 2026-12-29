package com.giapha.common.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Thư mục lưu tệp tải lên ngoài webroot (volume uploads trong Docker, NFR-20). */
@ConfigurationProperties("app.storage")
public record StorageProperties(Path uploadsDir) {

    public StorageProperties {
        if (uploadsDir == null) {
            uploadsDir = Path.of("/app/uploads");
        }
    }
}
