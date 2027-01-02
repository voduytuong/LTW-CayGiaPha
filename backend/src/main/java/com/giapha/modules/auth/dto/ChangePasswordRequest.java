package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Mật khẩu hiện tại quá dài không bị báo ở đây: trả như sai mật khẩu, giống lúc đăng nhập (SRS-39). */
public record ChangePasswordRequest(
        @NotEmpty(message = "Bạn chưa nhập mật khẩu hiện tại")
        String currentPassword,

        @NotNull(message = "Bạn chưa nhập mật khẩu mới")
        @NewPassword
        String newPassword) {

    /** Không in mật khẩu ra log. */
    @Override
    public String toString() {
        return "ChangePasswordRequest[]";
    }
}
