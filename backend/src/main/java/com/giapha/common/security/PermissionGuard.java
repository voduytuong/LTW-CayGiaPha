package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.genealogy.api.BranchQuery;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Kiểm tra quyền ở tầng Service (FR-08). Mỗi hàm không trả gì khi được phép, ném ApiException khi bị từ chối:
 * PERM_002 khi chưa được duyệt vào dòng họ nào, PERM_001 khi thuộc dòng họ khác hoặc không đủ vai trò.
 *
 * <p>Quản trị viên qua được mọi hàm dù không thuộc dòng họ nào (SRS-07). Tư cách trong dòng họ đọc lại từ cơ sở
 * dữ liệu ở mỗi lần gọi, nên đổi vai trò có hiệu lực ngay, không cần đăng nhập lại.
 */
@Component
public class PermissionGuard {

    private final MembershipQuery memberships;
    private final BranchQuery branches;

    /** Lazy: Service hiện thực hai interface này cũng cần PermissionGuard, tạo ngay sẽ thành vòng phụ thuộc. */
    public PermissionGuard(@Lazy MembershipQuery memberships, @Lazy BranchQuery branches) {
        this.memberships = memberships;
        this.branches = branches;
    }

    /** Người gọi đã được duyệt vào dòng họ này. */
    public void requireMember(UUID familyId) {
        AuthenticatedUser user = CurrentUser.require();
        if (!user.isSystemAdmin()) {
            membershipIn(familyId, user);
        }
    }

    /**
     * Người gọi là Trưởng họ, hoặc Trưởng chi của chi này hay của chi cấp trên nó.
     *
     * @param branchId null nghĩa là phạm vi cả họ, chỉ Trưởng họ được phép. Nơi gọi phải tự bảo đảm chi này thuộc
     *                 {@code familyId}, ví dụ đọc chi theo cả hai mã
     */
    public void requireManager(UUID familyId, UUID branchId) {
        AuthenticatedUser user = CurrentUser.require();
        if (user.isSystemAdmin()) {
            return;
        }
        MembershipView membership = membershipIn(familyId, user);
        if (!membership.isFamilyHead() && !managesBranch(membership, branchId)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    /** Người gọi là Trưởng họ của dòng họ này. */
    public void requireFamilyAdmin(UUID familyId) {
        AuthenticatedUser user = CurrentUser.require();
        if (!user.isSystemAdmin() && !membershipIn(familyId, user).isFamilyHead()) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    /** Người gọi là Quản trị viên hệ thống. */
    public void requireSystemAdmin() {
        if (!CurrentUser.require().isSystemAdmin()) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    private MembershipView membershipIn(UUID familyId, AuthenticatedUser user) {
        MembershipView membership = memberships.getMembership(user.userId());
        if (membership == null) {
            throw new ApiException(ErrorCode.PERM_002);
        }
        if (!membership.familyId().equals(familyId)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        return membership;
    }

    private boolean managesBranch(MembershipView membership, UUID branchId) {
        return branchId != null && membership.isBranchHead()
                && branches.getSubtreeIds(membership.branchId()).contains(branchId);
    }
}
