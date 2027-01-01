package com.giapha.modules.auth.dto;

import java.time.Instant;

/** Mã vừa cấp. Chỉ có trong phản hồi này, máy chủ không lưu mã gốc. */
public record PasswordResetCodeResponse(String code, Instant expiresAt) {

    /** Không in mã ra log. */
    @Override
    public String toString() {
        return "PasswordResetCodeResponse[expiresAt=" + expiresAt + "]";
    }
}
