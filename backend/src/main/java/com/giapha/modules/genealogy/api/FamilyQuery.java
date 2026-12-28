package com.giapha.modules.genealogy.api;

import java.util.UUID;

/** Đọc dòng họ từ module khác. */
public interface FamilyQuery {

    /** Ném NOT_FOUND_001 khi dòng họ không tồn tại hoặc đã xóa. */
    FamilyView getFamily(UUID familyId);

    record FamilyView(UUID id, String name, String description) {
    }
}
