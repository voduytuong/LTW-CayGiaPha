package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LockUserRequest(
        @NotBlank(message = "Cần nhập lý do khóa")
        @Size(max = 255, message = "Lý do tối đa 255 ký tự")
        String reason) {

    public LockUserRequest {
        reason = reason == null ? null : reason.strip();
    }
}
