package com.giapha.modules.auth.api;

import java.util.UUID;

/** Thay đổi tư cách thành viên từ module khác. */
public interface MembershipCommand {

    /** Ghi người tạo dòng họ là Trưởng họ: BRANCH_ADMIN, đã duyệt, không gán chi (FR-16). */
    void addFamilyHead(UUID userId, UUID familyId);
}
