package com.giapha.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.giapha.modules.auth.entity.RoleName;
import java.util.List;
import java.util.UUID;

/**
 * Cặp token của một phiên.
 *
 * @param user chỉ có trong phản hồi đăng nhập, không có khi làm mới token
 */
public record TokenResponse(String accessToken, String refreshToken,
                            @JsonInclude(JsonInclude.Include.NON_NULL) UserSummary user) {

    public record UserSummary(UUID id, String email, String fullName, List<RoleName> roles) {
    }

    /** Không in token ra log. */
    @Override
    public String toString() {
        return "TokenResponse[user=" + (user == null ? null : user.id()) + "]";
    }
}
