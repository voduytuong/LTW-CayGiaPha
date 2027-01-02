package com.giapha.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Thân PATCH /join-requests/{id}. status: APPROVED, REJECTED hoặc CANCELLED. */
public record JoinRequestReviewRequest(@NotBlank(message = "Thiếu trạng thái") String status,
                                       String rejectReason, java.util.UUID personId) {
}
