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
 * Hồ sơ tài khoản.
 *
 * @param membership null khi chưa thuộc và chưa xin vào dòng họ nào
 */
public record UserProfileResponse(UUID id, String email, String fullName, String phone, LocalDate dateOfBirth,
                                  UserStatus status, List<RoleName> roles, MembershipResponse membership,
                                  Instant lastLoginAt, Instant createdAt) {

    public static UserProfileResponse of(User user, Set<RoleName> roles, MembershipResponse membership) {
        return new UserProfileResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getDateOfBirth(), user.getStatus(), roles.stream().sorted().toList(), membership,
                user.getLastLoginAt(), user.getCreatedAt());
    }
}
