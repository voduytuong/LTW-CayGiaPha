package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Thân PATCH /join-requests/{id}. Tuần này mới nhận CANCELLED; duyệt và từ chối làm sau. */
public record JoinRequestReviewRequest(@NotBlank(message = "Thiếu trạng thái") String status) {
}
