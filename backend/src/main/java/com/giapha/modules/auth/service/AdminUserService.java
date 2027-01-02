package com.giapha.modules.auth.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.common.web.PageRequests;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.auth.dto.AdminUserFilter;
import com.giapha.modules.auth.dto.AdminUserResponse;
import com.giapha.modules.auth.dto.AssignFamilyRequest;
import com.giapha.modules.auth.dto.MembershipResponse;
import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.entity.UserRole;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.modules.auth.repository.UserRoleRepository.RoleView;
import com.giapha.modules.auth.repository.UserSearch;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Quản trị viên quản lý người dùng (FR-84). Mọi thao tác ghi đều có nhật ký. */
@Service
public class AdminUserService {

    private static final String USER = "USER";
    private static final Map<String, String> SORTABLE = Map.of("createdAt", "createdAt", "fullName", "searchName",
            "email", "email", "lastLoginAt", "lastLoginAt");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserCommand userCommand;
    private final MembershipQuery membershipQuery;
    private final MembershipCommand membershipCommand;
    private final MyMembershipService memberships;
    private final PermissionGuard permissionGuard;
    private final AuditLogger auditLogger;

    public AdminUserService(UserRepository userRepository, RoleRepository roleRepository,
                            UserRoleRepository userRoleRepository, UserCommand userCommand,
                            MembershipQuery membershipQuery, MembershipCommand membershipCommand,
                            MyMembershipService memberships, PermissionGuard permissionGuard,
                            AuditLogger auditLogger) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userCommand = userCommand;
        this.membershipQuery = membershipQuery;
        this.membershipCommand = membershipCommand;
        this.memberships = memberships;
        this.permissionGuard = permissionGuard;
        this.auditLogger = auditLogger;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> search(AdminUserFilter filter, int page, int size, String sort) {
        permissionGuard.requireSystemAdmin();
        Page<User> found = userRepository.findAll(UserSearch.where(filter),
                PageRequests.of(page, size, sort, SORTABLE));

        // Vai trò, dòng họ của cả trang lấy một lượt, không hỏi lại cho từng dòng.
        List<UUID> ids = found.map(User::getId).getContent();
        Map<UUID, Set<RoleName>> roles = userRoleRepository.findRolesOfUsers(ids).stream().collect(
                Collectors.groupingBy(RoleView::getUserId, Collectors.mapping(RoleView::getCode, Collectors.toSet())));
        Map<UUID, MembershipResponse> latest = memberships.findLatest(ids);
        return found.map(user -> AdminUserResponse.of(user, roles.getOrDefault(user.getId(), Set.of()),
                latest.get(user.getId())));
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(UUID userId) {
        permissionGuard.requireSystemAdmin();
        return describe(userId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUserResponse lock(UUID userId, String reason) {
        beginChange();
        rejectSelf(userId, "Bạn không thể khóa tài khoản của chính mình");
        if (!userCommand.lock(userId, reason)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đã bị khóa từ trước");
        }
        return describe(userId);
    }

    /** Mở được với mọi lý do khóa; không tự gắn lại hồ sơ trên cây (SRS-08). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUserResponse unlock(UUID userId) {
        beginChange();
        if (!userCommand.unlock(userId)) {
            throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đang hoạt động, không cần mở khóa");
        }
        return describe(userId);
    }

    /** Quản trị viên không thuộc dòng họ nào (FR-12, SRS-18). Cấp lại cho người đã có quyền thì giữ nguyên. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUserResponse grantSystemAdmin(UUID userId) {
        Role role = beginChange();
        holdAccount(userId);
        if (userRoleRepository.findActive(userId, role.getId()).isEmpty()) {
            if (membershipQuery.hasActiveMembership(userId)) {
                throw new ApiException(ErrorCode.CONFLICT_001, "Tài khoản đang thuộc hoặc đang chờ vào một dòng họ"
                        + " nên chưa thể cấp vai trò Quản trị viên");
            }
            userRoleRepository.save(new UserRole(userId, role.getId()));
            auditRoleChange(userId, "GRANTED");
        }
        return describe(userId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUserResponse revokeSystemAdmin(UUID userId) {
        Role role = beginChange();
        rejectSelf(userId, "Bạn không thể thu quyền Quản trị viên của chính mình");
        holdAccount(userId);
        userRoleRepository.findActive(userId, role.getId()).ifPresent(active -> {
            active.softDelete();
            auditRoleChange(userId, "REVOKED");
        });
        return describe(userId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminUserResponse assignFamily(UUID userId, AssignFamilyRequest request) {
        beginChange();
        membershipCommand.assign(userId, request.familyId(), request.branchId(), request.role());
        return describe(userId);
    }

    /**
     * Thao tác ghi của các Quản trị viên chạy lần lượt, và người gọi được kiểm tra lại sau khi tới lượt. Thiếu bước
     * này thì hai Quản trị viên khóa hoặc thu quyền nhau cùng lúc sẽ làm hệ thống không còn ai quản trị.
     */
    private Role beginChange() {
        permissionGuard.requireSystemAdmin();
        Role role = roleRepository.findByCodeForUpdate(RoleName.SYSTEM_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Thiếu vai trò SYSTEM_ADMIN trong cơ sở dữ liệu"));
        if (!userRoleRepository.isActiveUserWithRole(CurrentUser.require().userId(), RoleName.SYSTEM_ADMIN)) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        return role;
    }

    private void holdAccount(UUID userId) {
        if (userRepository.findActiveByIdForUpdate(userId).isEmpty()) {
            throw notFound();
        }
    }

    private static void rejectSelf(UUID userId, String message) {
        if (CurrentUser.require().userId().equals(userId)) {
            throw new ApiException(ErrorCode.CONFLICT_001, message);
        }
    }

    private void auditRoleChange(UUID userId, String change) {
        auditLogger.log(AuditAction.ROLE_CHANGED, USER, userId, null,
                Map.of("role", RoleName.SYSTEM_ADMIN.name(), "change", change));
    }

    private AdminUserResponse describe(UUID userId) {
        User user = userRepository.findActiveById(userId).orElseThrow(AdminUserService::notFound);
        return AdminUserResponse.of(user, userRoleRepository.findRoleNamesByUserId(userId),
                memberships.findLatest(List.of(userId)).get(userId));
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND_001, "Không tìm thấy tài khoản");
    }
}
