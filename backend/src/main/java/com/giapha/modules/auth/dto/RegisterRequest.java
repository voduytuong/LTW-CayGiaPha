package com.giapha.modules.auth.dto;

import com.giapha.common.util.TextNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Email và họ tên được chuẩn hóa ngay khi nhận, trước khi kiểm tra định dạng. */
public record RegisterRequest(
        @NotBlank(message = "Bạn chưa nhập họ tên")
        @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
        String fullName,

        @NotBlank(message = "Bạn chưa nhập email")
        @Email(message = "Email không đúng định dạng")
        @Size(max = 255, message = "Email tối đa 255 ký tự")
        String email,

        @NotNull(message = "Bạn chưa nhập mật khẩu")
        @NewPassword
        String password,

        @NotNull(message = "Bạn chưa nhập ngày sinh")
        @AccountBirthDate
        LocalDate dateOfBirth,

        @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự")
        String phone) {

    public RegisterRequest {
        fullName = fullName == null ? null : fullName.strip();
        email = TextNormalizer.normalizeEmail(email);
        phone = phone == null || phone.isBlank() ? null : phone.strip();
    }

    /** Không in mật khẩu ra log. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + "]";
    }
}
