package com.giapha.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.entity.User;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.support.IntegrationTest;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class MembershipQueryIntegrationTest {

    @Autowired
    private MembershipQuery membershipQuery;
    @Autowired
    private UserRepository users;
    @Autowired
    private JdbcTemplate jdbc;

    private final UUID familyId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @Test
    void approvedMemberBelongsToFamilyAndBranch() {
        UUID userId = save(branchId, "MEMBER", "APPROVED");

        assertThat(membershipQuery.getMembership(userId))
                .isEqualTo(new MembershipView(familyId, branchId, "MEMBER"));
    }

    @Test
    void branchAdminWithBranchIsNotFamilyHead() {
        MembershipView view = membershipQuery.getMembership(save(branchId, "BRANCH_ADMIN", "APPROVED"));

        assertThat(view.branchId()).isEqualTo(branchId);
        assertThat(view.isFamilyHead()).isFalse();
    }

    @Test
    void branchAdminWithoutBranchIsFamilyHead() {
        assertThat(membershipQuery.getMembership(save(null, "BRANCH_ADMIN", "APPROVED")).isFamilyHead()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "REJECTED", "CANCELLED", "REMOVED"})
    void returnsNullUnlessApproved(String status) {
        assertThat(membershipQuery.getMembership(save(null, "MEMBER", status))).isNull();
    }

    @Test
    void returnsNullWhenApprovalWasDeleted() {
        UUID userId = save(null, "MEMBER", "APPROVED");
        jdbc.update("UPDATE member_verification SET deleted_at = UTC_TIMESTAMP() WHERE user_id = ?", userId.toString());

        assertThat(membershipQuery.getMembership(userId)).isNull();
    }

    private UUID save(UUID branch, String role, String status) {
        UUID userId = users.saveAndFlush(new User("member-" + UUID.randomUUID() + "@example.com",
                "$2a$10$khong-phai-bam-that", "Lâm An", null, LocalDate.of(1990, 1, 1))).getId();
        jdbc.update("INSERT INTO member_verification"
                        + " (id, user_id, family_id, branch_id, role, status, reject_reason, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(),
                branch == null ? null : branch.toString(), role, status,
                "REJECTED".equals(status) ? "Sai thông tin" : null);
        return userId;
    }
}
