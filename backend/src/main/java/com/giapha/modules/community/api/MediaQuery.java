package com.giapha.modules.community.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Đọc và đối chiếu tệp đính kèm từ module khác (genealogy, heritage, events). */
public interface MediaQuery {

    /** Đọc thông tin tệp; ném NOT_FOUND_001 khi không tồn tại hoặc đã xóa. */
    MediaView getMedia(UUID mediaId);

    /** Kiểm tra tệp tồn tại và thuộc đúng dòng họ; khác dòng họ ném PERM_001. */
    MediaView requireInFamily(UUID mediaId, UUID familyId);

    /** Danh sách tệp đang gắn với một đối tượng trong dòng họ, xếp theo thứ tự tạo. */
    List<MediaView> findByOwner(UUID familyId, String ownerType, UUID ownerId);

    record MediaView(
            UUID id,
            UUID familyId,
            String ownerType,
            UUID ownerId,
            String url,
            String mimeType,
            String originalName,
            long fileSize,
            Instant createdAt) {
    }
}
