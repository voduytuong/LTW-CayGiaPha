package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record JoinRequestCreateRequest(
        @NotNull(message = "Nhập mã dòng họ hoặc mã chi") UUID joinCode,
        @Size(max = 255, message = "Lời nhắn tối đa 255 ký tự") String message) {
}
