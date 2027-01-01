package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.auth.entity.UserStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Bước 1 và 2 của FR-08: đọc access token, rồi kiểm tra tài khoản còn hoạt động và đọc lại vai trò ở mỗi yêu cầu.
 *
 * <p>Token không dùng được thì yêu cầu đi tiếp như chưa đăng nhập, kèm lý do để {@link SecurityErrorHandler} trả
 * đúng mã lỗi. Nhờ vậy trình duyệt còn giữ token cũ vẫn gọi được đường dẫn công khai như đăng nhập, làm mới token.
 *
 * <p>Không gắn {@code @Component}: Spring Boot sẽ chạy bộ lọc thêm một lần ngoài chuỗi của Spring Security.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final UserQuery userQuery;

    public JwtAuthenticationFilter(JwtService jwtService, UserQuery userQuery) {
        this.jwtService = jwtService;
        this.userQuery = userQuery;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            try {
                logIn(jwtService.parse(header.substring(BEARER.length())));
            } catch (ApiException ex) {
                request.setAttribute(SecurityErrorHandler.LOGIN_ERROR, ex);
            }
        }
        chain.doFilter(request, response);
    }

    private void logIn(AuthenticatedUser token) {
        if (statusOf(token) != UserStatus.ACTIVE) {
            throw new ApiException(ErrorCode.AUTH_003);
        }
        // Vai trò ghi trong token có thể đã cũ: cấp hay thu quyền Quản trị viên phải có hiệu lực ngay (FR-84).
        Set<String> roles = userQuery.getRoles(token.userId()).stream().map(Enum::name).collect(Collectors.toSet());
        AuthenticatedUser user = new AuthenticatedUser(token.userId(), token.sessionId(), roles);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        SecurityContextHolder.setContext(context);
    }

    private UserStatus statusOf(AuthenticatedUser user) {
        try {
            return userQuery.getStatus(user.userId());
        } catch (ApiException ex) {
            // Tài khoản đã xóa: token không còn ứng với ai, không phải "không tìm thấy tài nguyên".
            throw new ApiException(ErrorCode.AUTH_002);
        }
    }
}
