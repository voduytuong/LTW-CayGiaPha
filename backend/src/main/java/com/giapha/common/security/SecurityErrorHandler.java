package com.giapha.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.web.ApiError;
import com.giapha.common.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Trả lỗi đúng định dạng chung cho các lỗi xảy ra trong bộ lọc, trước khi tới Controller. */
@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    /** Thuộc tính của yêu cầu, giữ lỗi mà bộ lọc gặp khi đọc token. */
    static final String LOGIN_ERROR = SecurityErrorHandler.class.getName() + ".LOGIN_ERROR";

    private final ObjectMapper objectMapper;

    public SecurityErrorHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Chưa đăng nhập, hoặc token không dùng được: hết hạn (AUTH_002), tài khoản bị khóa (AUTH_003). */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        write(response, request.getAttribute(LOGIN_ERROR) instanceof ApiException loginError
                ? loginError : new ApiException(ErrorCode.AUTH_002));
    }

    /** Đã đăng nhập nhưng bị từ chối. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        write(response, new ApiException(ErrorCode.PERM_001));
    }

    public void write(HttpServletResponse response, ApiException ex) throws IOException {
        response.setStatus(ex.getCode().status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (ex.getRetryAfterSeconds() != null) {
            response.setHeader(HttpHeaders.RETRY_AFTER, ex.getRetryAfterSeconds().toString());
        }
        ApiError error = new ApiError(ex.getCode().name(), ex.getMessage(), ex.getDetails());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(error));
    }
}
