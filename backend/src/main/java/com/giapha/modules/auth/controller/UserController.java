package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.auth.dto.ChangePasswordRequest;
import com.giapha.modules.auth.dto.MembershipResponse;
import com.giapha.modules.auth.dto.RegisterRequest;
import com.giapha.modules.auth.dto.UpdateProfileRequest;
import com.giapha.modules.auth.dto.UserProfileResponse;
import com.giapha.modules.auth.service.MyMembershipService;
import com.giapha.modules.auth.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Tài khoản (FR-01, FR-05, FR-09). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final MyMembershipService myMembershipService;

    public UserController(UserService userService, MyMembershipService myMembershipService) {
        this.userService = userService;
        this.myMembershipService = myMembershipService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserProfileResponse> registerUser(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(userService.register(request));
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> getMyProfile() {
        return ApiResponse.ok(userService.getProfile());
    }

    @PatchMapping("/me")
    public ApiResponse<UserProfileResponse> updateMyProfile(@Valid @RequestBody UpdateProfileRequest request) {
        userService.updateProfile(request);
        return ApiResponse.ok(userService.getProfile());
    }

    @PutMapping("/me/password")
    public ApiResponse<Void> changeMyPassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me/membership")
    public ApiResponse<MembershipResponse> getMyMembership() {
        return ApiResponse.ok(myMembershipService.get());
    }
}
