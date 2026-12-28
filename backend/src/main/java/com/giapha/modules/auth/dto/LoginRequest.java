package com.giapha.modules.auth.dto;

import com.giapha.common.util.TextNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Mật khẩu quá dài không bị báo ở đây: trả AUTH_001 như sai mật khẩu (SRS-39). */
public record LoginRequest(
        @NotBlank(message = "Bạn chưa nhập email")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 255, message = "Email tối đa 255 ký tự")
        String email,

        @NotEmpty(message = "Bạn chưa nhập mật khẩu")
        String password) {

    public LoginRequest {
        email = TextNormalizer.normalizeEmail(email);
    }

    /** Không in mật khẩu ra log. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
