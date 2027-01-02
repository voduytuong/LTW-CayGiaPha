package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.auth.dto.AdminUserFilter;
import com.giapha.modules.auth.dto.AdminUserResponse;
import com.giapha.modules.auth.dto.AssignFamilyRequest;
import com.giapha.modules.auth.dto.LockUserRequest;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserStatus;
import com.giapha.modules.auth.service.AdminUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Quản lý người dùng (FR-84, UC27). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public PageResponse<AdminUserResponse> searchUsers(
            @RequestParam(required = false) @Size(max = 100, message = "Từ khóa tối đa 100 ký tự") String q,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) RoleName role,
            @RequestParam(required = false) UUID familyId,
            @RequestParam(defaultValue = "false") boolean familyHead,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return PageResponse.of(adminUserService.search(
                new AdminUserFilter(q, status, role, familyId, familyHead), page, size, sort));
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminUserResponse> getUserForAdmin(@PathVariable UUID id) {
        return ApiResponse.ok(adminUserService.get(id));
    }

    @PutMapping("/{id}/lock")
    public ApiResponse<AdminUserResponse> lockUser(@PathVariable UUID id,
                                                   @Valid @RequestBody LockUserRequest request) {
        return ApiResponse.ok(adminUserService.lock(id, request.reason()));
    }

    @DeleteMapping("/{id}/lock")
    public ApiResponse<AdminUserResponse> unlockUser(@PathVariable UUID id) {
        return ApiResponse.ok(adminUserService.unlock(id));
    }

    @PutMapping("/{id}/roles/SYSTEM_ADMIN")
    public ApiResponse<AdminUserResponse> grantSystemAdmin(@PathVariable UUID id) {
        return ApiResponse.ok(adminUserService.grantSystemAdmin(id));
    }

    @DeleteMapping("/{id}/roles/SYSTEM_ADMIN")
    public ApiResponse<AdminUserResponse> revokeSystemAdmin(@PathVariable UUID id) {
        return ApiResponse.ok(adminUserService.revokeSystemAdmin(id));
    }

    @PutMapping("/{id}/membership")
    public ApiResponse<AdminUserResponse> assignFamily(@PathVariable UUID id,
                                                       @Valid @RequestBody AssignFamilyRequest request) {
        return ApiResponse.ok(adminUserService.assignFamily(id, request));
    }
}
