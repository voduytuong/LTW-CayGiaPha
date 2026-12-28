package com.giapha.modules.auth.api;

import java.util.UUID;

/**
 * Tư cách của một tài khoản trong dòng họ, chỉ tính khi đã được duyệt (APPROVED).
 *
 * @param branchId chi của người đó; null khi chưa gán chi, hoặc khi là Trưởng họ
 * @param role     MEMBER hoặc BRANCH_ADMIN
 */
public record MembershipView(UUID familyId, UUID branchId, String role) {

    private static final String BRANCH_ADMIN = "BRANCH_ADMIN";

    /** Trưởng họ là BRANCH_ADMIN không gán chi (SRS-17). */
    public boolean isFamilyHead() {
        return BRANCH_ADMIN.equals(role) && branchId == null;
    }

    /** Trưởng chi của {@link #branchId()}. */
    public boolean isBranchHead() {
        return BRANCH_ADMIN.equals(role) && branchId != null;
    }
}
