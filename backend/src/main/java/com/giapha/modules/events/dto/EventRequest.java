package com.giapha.modules.events.dto;

import com.giapha.modules.events.entity.EventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record EventRequest(
        @NotNull(message = "Chọn loại sự kiện") EventType eventType,
        @NotBlank(message = "Nhập tên sự kiện") @Size(max = 255, message = "Tối đa 255 ký tự") String title,
        @Size(max = 5000, message = "Tối đa 5000 ký tự") String description,
        @NotNull(message = "Nhập thời gian bắt đầu") Instant startAt,
        Instant endAt,
        @Size(max = 255, message = "Tối đa 255 ký tự") String location,
        UUID branchId,
        UUID memorialPersonId) {
}
