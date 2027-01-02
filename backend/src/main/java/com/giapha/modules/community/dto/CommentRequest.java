package com.giapha.modules.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Dữ liệu đầu vào khi thêm bình luận hoặc trả lời bình luận một cấp (FR-67, SRS-30). */
public record CommentRequest(
        UUID parentCommentId,
        @NotBlank(message = "Nội dung bình luận không được để trống")
        @Size(max = 2000, message = "Nội dung bình luận tối đa 2000 ký tự")
        String content) {
}
