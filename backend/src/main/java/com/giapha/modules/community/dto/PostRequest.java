package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Dữ liệu tạo hoặc sửa bài viết trên bảng tin (FR-65, FR-66). */
public record PostRequest(
        PostType postType,
        @NotNull(message = "Vui lòng chọn đối tượng xem")
        PostAudience audience,
        UUID branchId,
        @NotBlank(message = "Nội dung bài viết không được để trống")
        @Size(max = 5000, message = "Nội dung bài viết tối đa 5000 ký tự")
        String content,
        @Size(max = 10, message = "Mỗi bài viết đính kèm tối đa 10 ảnh")
        List<UUID> mediaIds) {
}
