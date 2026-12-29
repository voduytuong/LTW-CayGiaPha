package com.giapha.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.genealogy.api.BranchQuery;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Bước 3 và 4 của FR-08: tư cách trong dòng họ, rồi vai trò và phạm vi chi. */
class PermissionGuardTest {

    private final MembershipQuery memberships = mock(MembershipQuery.class);
    private final BranchQuery branches = mock(BranchQuery.class);
    private final PermissionGuard guard = new PermissionGuard(memberships, branches);

    private final UUID familyId = UUID.randomUUID();
    private final UUID otherFamilyId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID childBranchId = UUID.randomUUID();
    private final UUID otherBranchId = UUID.randomUUID();

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void systemAdminCheckPassesOnlyForSystemAdmin() {
        loginAs("SYSTEM_ADMIN");
        assertAllowed(guard::requireSystemAdmin);

        loginAs("MEMBER");
        assertRejected(guard::requireSystemAdmin, ErrorCode.PERM_001);
    }

    @Test
    void everyCheckWithoutLoginAsksToLogIn() {
        assertRejected(guard::requireSystemAdmin, ErrorCode.AUTH_002);
        assertRejected(() -> guard.requireMember(familyId), ErrorCode.AUTH_002);
        assertRejected(() -> guard.requireManager(familyId, branchId), ErrorCode.AUTH_002);
        assertRejected(() -> guard.requireFamilyAdmin(familyId), ErrorCode.AUTH_002);
    }

    /** SRS-07: Quản trị viên không thuộc dòng họ nào nhưng không bị chặn ở bước dòng họ và phạm vi chi. */
    @Test
    void systemAdminPassesFamilyChecksWithoutMembership() {
        loginAs("SYSTEM_ADMIN");

        assertAllowed(() -> guard.requireMember(familyId));
        assertAllowed(() -> guard.requireManager(familyId, branchId));
        assertAllowed(() -> guard.requireManager(familyId, null));
        assertAllowed(() -> guard.requireFamilyAdmin(familyId));
    }

    @Test
    void accountWithoutFamilyIsToldItIsNotApproved() {
        loginAs("MEMBER");

        assertRejected(() -> guard.requireMember(familyId), ErrorCode.PERM_002);
        assertRejected(() -> guard.requireManager(familyId, branchId), ErrorCode.PERM_002);
        assertRejected(() -> guard.requireFamilyAdmin(familyId), ErrorCode.PERM_002);
    }

    @Test
    void plainMemberOnlyReadsOwnFamily() {
        loginWithMembership(branchId, "MEMBER");

        assertAllowed(() -> guard.requireMember(familyId));
        assertRejected(() -> guard.requireManager(familyId, branchId), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireManager(familyId, null), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireFamilyAdmin(familyId), ErrorCode.PERM_001);
    }

    @Test
    void branchHeadManagesOwnBranchAndItsChildrenOnly() {
        loginWithMembership(branchId, "BRANCH_ADMIN");
        when(branches.getSubtreeIds(branchId)).thenReturn(Set.of(branchId, childBranchId));

        assertAllowed(() -> guard.requireMember(familyId));
        assertAllowed(() -> guard.requireManager(familyId, branchId));
        assertAllowed(() -> guard.requireManager(familyId, childBranchId));
        assertRejected(() -> guard.requireManager(familyId, otherBranchId), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireManager(familyId, null), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireFamilyAdmin(familyId), ErrorCode.PERM_001);
    }

    @Test
    void familyHeadManagesWholeFamily() {
        loginWithMembership(null, "BRANCH_ADMIN");

        assertAllowed(() -> guard.requireMember(familyId));
        assertAllowed(() -> guard.requireManager(familyId, otherBranchId));
        assertAllowed(() -> guard.requireManager(familyId, null));
        assertAllowed(() -> guard.requireFamilyAdmin(familyId));
    }

    /** NFR-17: vai trò cao đến đâu ở dòng họ này cũng không có quyền gì ở dòng họ khác. */
    @Test
    void familyHeadHasNoPowerInAnotherFamily() {
        loginWithMembership(null, "BRANCH_ADMIN");

        assertRejected(() -> guard.requireMember(otherFamilyId), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireManager(otherFamilyId, otherBranchId), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireManager(otherFamilyId, null), ErrorCode.PERM_001);
        assertRejected(() -> guard.requireFamilyAdmin(otherFamilyId), ErrorCode.PERM_001);
    }

    private static void assertAllowed(ThrowingCallable check) {
        assertThatCode(check).doesNotThrowAnyException();
    }

    private static void assertRejected(ThrowingCallable check, ErrorCode code) {
        assertThatThrownBy(check).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(code));
    }

    private void loginWithMembership(UUID ownBranchId, String role) {
        UUID userId = loginAs("MEMBER");
        when(memberships.getMembership(userId)).thenReturn(new MembershipView(familyId, ownBranchId, role));
    }

    private static UUID loginAs(String role) {
        AuthenticatedUser user = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), Set.of(role));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
        return user.userId();
    }
}
