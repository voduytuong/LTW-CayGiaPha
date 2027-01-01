package com.giapha.modules.genealogy.api;

import java.util.Optional;
import java.util.UUID;

/** Đọc dòng họ từ module khác. */
public interface FamilyQuery {

    /** Ném NOT_FOUND_001 khi dòng họ không tồn tại hoặc đã xóa. */
    FamilyView getFamily(UUID familyId);

    /** Như trên nhưng không ném lỗi, dùng khi chưa biết mã thuộc loại nào. */
    Optional<FamilyView> findFamily(UUID id);

    record FamilyView(UUID id, String name, String description) {
    }
}
