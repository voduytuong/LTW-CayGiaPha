package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.auth.dto.RegisterRequest;
import com.giapha.modules.auth.dto.UserProfileResponse;
import com.giapha.modules.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Tài khoản (FR-01). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserProfileResponse> registerUser(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(userService.register(request));
    }
}
