package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Lấy người đang gọi API ở bất kỳ lớp nào, không cần truyền qua tham số. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** Người đang gọi; ném AUTH_002 khi chưa đăng nhập. */
    public static AuthenticatedUser require() {
        return find().orElseThrow(() -> new ApiException(ErrorCode.AUTH_002));
    }

    /** Rỗng khi chưa đăng nhập, ví dụ lúc đăng ký hoặc trong việc chạy định kỳ. */
    public static Optional<AuthenticatedUser> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user
                ? Optional.of(user)
                : Optional.empty();
    }
}
