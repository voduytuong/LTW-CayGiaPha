package com.giapha.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class PermissionGuardTest {

    private final PermissionGuard guard = new PermissionGuard();

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void systemAdminCheckPassesOnlyForSystemAdmin() {
        loginAs("SYSTEM_ADMIN");
        assertThatCode(guard::requireSystemAdmin).doesNotThrowAnyException();

        loginAs("MEMBER");
        assertRejected(guard::requireSystemAdmin, ErrorCode.PERM_001);
    }

    @Test
    void systemAdminCheckWithoutLoginAsksToLogIn() {
        assertRejected(guard::requireSystemAdmin, ErrorCode.AUTH_002);
    }

    @Test
    void familyChecksRejectEveryoneUntilMembershipIsConnected() {
        loginAs("MEMBER");
        UUID familyId = UUID.randomUUID();

        assertRejected(() -> guard.requireMember(familyId), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireManager(familyId, UUID.randomUUID()), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireFamilyAdmin(familyId), ErrorCode.PERM_001);
    }

    private static void assertRejected(ThrowingCallable check, ErrorCode code) {
        assertThatThrownBy(check).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(code));
    }

    private static void loginAs(String role) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), Set.of(role));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
}
