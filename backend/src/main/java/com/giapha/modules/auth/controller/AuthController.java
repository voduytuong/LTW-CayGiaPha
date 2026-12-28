package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.auth.dto.LoginRequest;
import com.giapha.modules.auth.dto.TokenResponse;
import com.giapha.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Đăng nhập và phiên (FR-02). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }
}
