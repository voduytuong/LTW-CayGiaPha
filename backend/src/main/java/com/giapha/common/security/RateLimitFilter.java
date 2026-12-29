package com.giapha.common.security;

import com.giapha.common.exception.ApiException;
import com.giapha.common.web.ClientIpResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Giới hạn làm mới token theo địa chỉ IP (FR-03, SRS-03), đếm cả lần gửi token sai.
 * Giới hạn đăng nhập đếm theo cặp IP và email nên nằm trong AuthService, vì email ở trong thân yêu cầu.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    /** So theo đường dẫn đã giải mã như Spring MVC, để viết đường dẫn kiểu %72efresh không né được giới hạn. */
    private static final RequestMatcher REFRESH =
            AntPathRequestMatcher.antMatcher(HttpMethod.POST, "/api/v1/auth/refresh");

    private final RateLimiter rateLimiter;
    private final ClientIpResolver ipResolver;
    private final SecurityErrorHandler errorHandler;

    public RateLimitFilter(RateLimiter rateLimiter, ClientIpResolver ipResolver, SecurityErrorHandler errorHandler) {
        this.rateLimiter = rateLimiter;
        this.ipResolver = ipResolver;
        this.errorHandler = errorHandler;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !REFRESH.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            rateLimiter.acquire(ipResolver.resolve(request));
        } catch (ApiException ex) {
            errorHandler.write(response, ex);
            return;
        }
        chain.doFilter(request, response);
    }
}
