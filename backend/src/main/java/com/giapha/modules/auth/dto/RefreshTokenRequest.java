package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(@NotBlank(message = "Không được để trống") String refreshToken) {

    /** Không in token ra log. */
    @Override
    public String toString() {
        return "RefreshTokenRequest[refreshToken=***]";
    }
}
