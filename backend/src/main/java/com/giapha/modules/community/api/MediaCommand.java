package com.giapha.modules.community.api;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

/**
 * Giao diện ghi tệp đính kèm cho các module khác (events, heritage, genealogy) dùng để gắn, gỡ
 * và dọn tệp mồ côi mà không truy cập thẳng bảng {@code media} (CONTRIBUTING.md mục 3, NFR-20).
 */
public interface MediaCommand {

    /**
     * Gắn một hoặc nhiều tệp đã tải lên vào đối tượng sở hữu (sự kiện, tài liệu, câu chuyện, hồ sơ).
     * Kiểm tra tệp tồn tại, cùng dòng họ, đúng mục đích và chưa gắn cho nội dung khác.
     */
    void attachToOwner(UUID familyId, String ownerType, UUID ownerId, Collection<UUID> mediaIds);

    /** Xóa mềm toàn bộ tệp đang gắn với một đối tượng khi đối tượng đó bị xóa. */
    void deleteByOwner(UUID familyId, String ownerType, UUID ownerId);

    /**
     * Dọn các tệp đã tải lên nhưng chưa gắn vào đối tượng nào ({@code owner_id IS NULL}) tạo trước mốc
     * {@code createdBefore}: xóa mềm bản ghi và xóa tệp vật lý trong volume {@code uploads}.
     *
     * @return số tệp mồ côi đã dọn
     */
    int cleanupOrphaned(Instant createdBefore);
}
