package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.ClientIpResolver;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.dto.RefreshTokenRequest;
import com.giapha.modules.auth.dto.TokenResponse;
import com.giapha.modules.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đăng nhập, phiên (FR-02 đến FR-04, FR-06). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final ClientIpResolver ipResolver;

    public AuthController(AuthService authService, ClientIpResolver ipResolver) {
        this.authService = authService;
        this.ipResolver = ipResolver;
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return ApiResponse.ok(authService.login(request, ipResolver.resolve(http)));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @DeleteMapping("/sessions/current")
    public ApiResponse<Void> logout() {
        authService.logout();
        return ApiResponse.ok(null);
    }
}
