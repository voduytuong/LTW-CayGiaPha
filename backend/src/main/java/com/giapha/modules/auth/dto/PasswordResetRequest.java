package com.giapha.modules.auth.dto;

import com.giapha.common.util.TextNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** Mã được bỏ khoảng trắng và đổi chữ hoa khi nhận, vì người dùng chép tay theo lời đọc. */
public record PasswordResetRequest(
        @NotBlank(message = "Bạn chưa nhập email")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 255, message = "Email tối đa 255 ký tự")
        String email,

        @NotNull(message = "Bạn chưa nhập mã đặt lại")
        @Size(min = 8, max = 8, message = "Mã gồm 8 ký tự")
        String code,

        @NotNull(message = "Bạn chưa nhập mật khẩu mới")
        @NewPassword
        String newPassword) {

    public PasswordResetRequest {
        email = TextNormalizer.normalizeEmail(email);
        code = code == null || code.isBlank() ? null : code.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Không in mã và mật khẩu ra log. */
    @Override
    public String toString() {
        return "PasswordResetRequest[email=" + email + "]";
    }
}
