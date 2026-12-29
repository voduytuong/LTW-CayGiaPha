package com.giapha.modules.community.api;

import java.time.Instant;
import java.util.UUID;

/** Đọc thông tin tóm tắt bài viết từ module khác (thống kê hoạt động, kiểm duyệt). */
public interface PostQuery {

    /** Đọc thông tin cơ bản của bài viết; ném NOT_FOUND_001 khi không tồn tại hoặc đã xóa. */
    PostView getPost(UUID postId);

    /** Tổng số bài viết đang hiển thị của một dòng họ. */
    long countVisibleByFamily(UUID familyId);

    record PostView(UUID id, UUID familyId, UUID branchId, UUID authorId, Instant createdAt) {
    }
}
