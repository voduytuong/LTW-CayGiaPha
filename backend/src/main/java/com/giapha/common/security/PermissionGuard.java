package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Kiểm tra quyền ở tầng Service (FR-08). Mỗi hàm không trả gì khi được phép, ném ApiException khi bị từ chối.
 *
 * <p>Ba hàm theo dòng họ đang từ chối tất cả. Phần kiểm tra thật nối với MembershipQuery trong Thứ 4, 30/12;
 * chữ ký giữ nguyên nên các module gọi trước được.
 */
@Component
public class PermissionGuard {

    /** Người gọi đã được duyệt vào dòng họ này. */
    public void requireMember(UUID familyId) {
        denyUntilConnected();
    }

    /** Người gọi là Trưởng họ, hoặc Trưởng chi quản lý chi này; branchId null nghĩa là phạm vi cả họ. */
    public void requireManager(UUID familyId, UUID branchId) {
        denyUntilConnected();
    }

    /** Người gọi là Trưởng họ của dòng họ này. */
    public void requireFamilyAdmin(UUID familyId) {
        denyUntilConnected();
    }

    /** Người gọi là Quản trị viên hệ thống. */
    public void requireSystemAdmin() {
        if (!CurrentUser.require().isSystemAdmin()) {
            throw new ApiException(ErrorCode.PERM_001);
        }
    }

    private static void denyUntilConnected() {
        CurrentUser.require();
        throw new ApiException(ErrorCode.PERM_001);
    }
}
