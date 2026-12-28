package com.giapha.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Khóa ký access token, đọc từ biến môi trường JWT_SECRET.
 * Thời hạn token không nằm ở đây mà ở system_config, vì Quản trị viên đổi được khi đang chạy (FR-87).
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret) {

    /** Không in khóa ra log. */
    @Override
    public String toString() {
        return "JwtProperties[secret=***]";
    }
}
