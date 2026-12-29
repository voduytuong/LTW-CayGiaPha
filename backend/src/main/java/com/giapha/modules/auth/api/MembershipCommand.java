package com.giapha.modules.auth.api;

import java.util.UUID;

/** Thay đổi tư cách thành viên từ module khác. */
public interface MembershipCommand {

    /** Đang chờ duyệt hoặc đã là thành viên của một dòng họ. */
    boolean hasActiveMembership(UUID userId);

    /** Dòng họ còn tài khoản đang chờ duyệt hoặc đã được duyệt. */
    boolean hasActiveMembers(UUID familyId);

    /** Ghi người tạo dòng họ là Trưởng họ: BRANCH_ADMIN, đã duyệt, không gán chi (FR-16). */
    void addFamilyHead(UUID userId, UUID familyId);
}
