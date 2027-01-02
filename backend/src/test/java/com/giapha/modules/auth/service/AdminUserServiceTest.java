package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.UserCommand;
import com.giapha.modules.auth.dto.AdminUserFilter;
import com.giapha.modules.auth.entity.Role;
import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.RoleRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.support.TestLogin;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Luồng đầy đủ nằm ở AdminUserApiIntegrationTest. */
class AdminUserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final UserRoleRepository userRoles = mock(UserRoleRepository.class);
    private final UserCommand userCommand = mock(UserCommand.class);
    private final MembershipCommand membershipCommand = mock(MembershipCommand.class);
    private final MyMembershipService memberships = mock(MyMembershipService.class);
    private final AdminUserService service = new AdminUserService(users, roles, userRoles, userCommand,
            mock(MembershipQuery.class), membershipCommand, memberships, mock(PermissionGuard.class),
            mock(AuditLogger.class));
    private final UUID adminId = UUID.randomUUID();

    @BeforeEach
    void logIn() {
        SecurityContextHolder.getContext().setAuthentication(TestLogin.authentication(adminId, "SYSTEM_ADMIN"));
        when(roles.findByCodeForUpdate(RoleName.SYSTEM_ADMIN)).thenReturn(Optional.of(mock(Role.class)));
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    /** Vừa bị người khác khóa hoặc thu quyền trong lúc chờ tới lượt thì không được khóa lại người đó. */
    @Test
    void adminDemotedWhileWaitingCannotChangeAnything() {
        when(userRoles.isActiveUserWithRole(adminId, RoleName.SYSTEM_ADMIN)).thenReturn(false);

        assertThatThrownBy(() -> service.lock(UUID.randomUUID(), "Trả đũa")).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));

        verifyNoInteractions(userCommand, membershipCommand);
    }

    @Test
    void rejectsSelfBeforeTouchingTheAccount() {
        when(userRoles.isActiveUserWithRole(adminId, RoleName.SYSTEM_ADMIN)).thenReturn(true);

        assertThatThrownBy(() -> service.lock(adminId, "Tự khóa")).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.CONFLICT_001));

        verify(userCommand, never()).lock(any(), any());
    }

    /** Trang 20 dòng không được thành hàng chục câu truy vấn. */
    @Test
    void rolesAndFamiliesOfAPageAreLoadedOnce() {
        List<User> page = IntStream.range(0, 20).mapToObj(i -> {
            User user = new User(i + "@example.com", "bam", "Người " + i, null, LocalDate.of(1990, 1, 1));
            ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
            return user;
        }).toList();
        when(users.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(page));

        var found = service.search(new AdminUserFilter(null, null, null, null, false), 0, 20, "createdAt,desc");

        assertThat(found).hasSize(20);
        verify(userRoles, times(1)).findRolesOfUsers(anyCollection());
        verify(userRoles, never()).findRoleNamesByUserId(any());
        verify(memberships, times(1)).findLatest(anyCollection());
    }
}
