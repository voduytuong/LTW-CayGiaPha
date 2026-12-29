package com.giapha.modules.auth.api;

import java.util.UUID;

/** Đọc tư cách thành viên dòng họ. MembershipService hiện thực; PermissionGuard và các module khác gọi. */
public interface MembershipQuery {

    /** Trả null khi tài khoản chưa được duyệt vào dòng họ nào. */
    MembershipView getMembership(UUID userId);

    /** Đang chờ duyệt hoặc đã là thành viên của một dòng họ. */
    boolean hasActiveMembership(UUID userId);

    /** Dòng họ còn tài khoản đang chờ duyệt hoặc đã được duyệt. */
    boolean hasActiveMembers(UUID familyId);

    /** Chi còn tài khoản đang chờ duyệt hoặc đã được duyệt. */
    boolean hasActiveBranchMembers(UUID branchId);
}
