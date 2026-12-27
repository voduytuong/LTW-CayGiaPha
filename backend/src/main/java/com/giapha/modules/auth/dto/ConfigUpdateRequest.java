package com.giapha.modules.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ConfigUpdateRequest(
        @NotEmpty(message = "Cần ít nhất một khóa cấu hình") @Valid List<@NotNull Item> items) {

    public record Item(
            @NotBlank(message = "Thiếu tên khóa") @Size(max = 100, message = "Tên khóa tối đa 100 ký tự") String key,
            @NotNull(message = "Thiếu giá trị") @Size(max = 500, message = "Giá trị tối đa 500 ký tự") String value) {
    }
}
