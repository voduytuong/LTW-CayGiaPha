package com.giapha.common.security;

import java.util.Set;
import java.util.UUID;

/**
 * Người đang gọi API: mã tài khoản, mã phiên lấy từ access token, vai trò đọc lại từ cơ sở dữ liệu.
 *
 * @param sessionId mã của bản ghi refresh_token ứng với phiên này
 * @param roles     vai trò hệ thống: MEMBER, SYSTEM_ADMIN. Vai trò trong dòng họ xem ở MembershipQuery
 */
public record AuthenticatedUser(UUID userId, UUID sessionId, Set<String> roles) {

    public boolean isSystemAdmin() {
        return roles.contains("SYSTEM_ADMIN");
    }
}
