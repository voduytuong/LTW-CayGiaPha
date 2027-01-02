package com.giapha.modules.auth.dto;

import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Tài khoản nhìn từ trang quản trị: như hồ sơ cá nhân, thêm lý do khóa.
 *
 * @param lockReason có khi status là LOCKED
 * @param membership null khi chưa thuộc và chưa xin vào dòng họ nào
 */
public record AdminUserResponse(UUID id, String email, String fullName, String phone, LocalDate dateOfBirth,
                                UserStatus status, String lockReason, List<RoleName> roles,
                                MembershipResponse membership, Instant lastLoginAt, Instant createdAt) {

    public static AdminUserResponse of(User user, Set<RoleName> roles, MembershipResponse membership) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getDateOfBirth(), user.getStatus(), user.getLockReason(), roles.stream().sorted().toList(),
                membership, user.getLastLoginAt(), user.getCreatedAt());
    }
}
