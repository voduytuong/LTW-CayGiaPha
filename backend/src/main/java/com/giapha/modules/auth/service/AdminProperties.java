package com.giapha.modules.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Tài khoản Quản trị viên đầu tiên, đọc từ biến môi trường ADMIN_EMAIL, ADMIN_PASSWORD (FR-88). */
@ConfigurationProperties("app.admin")
public record AdminProperties(String email, String password) {

    /** Không in mật khẩu ra log. */
    @Override
    public String toString() {
        return "AdminProperties[password=***]";
    }
}
