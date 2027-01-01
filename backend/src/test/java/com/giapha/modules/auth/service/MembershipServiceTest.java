package com.giapha.modules.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import com.giapha.modules.auth.repository.UserRepository;
import com.giapha.modules.auth.repository.UserRoleRepository;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MembershipServiceTest {

    private final MemberVerificationRepository repository = mock(MemberVerificationRepository.class);
    private final MembershipService service = new MembershipService(repository, mock(UserRepository.class),
            mock(UserRoleRepository.class), mock(FamilyQuery.class), mock(BranchQuery.class), mock(AuditLogger.class),
            Clock.systemUTC());
    private final UUID userId = UUID.randomUUID();

    @Test
    void returnsNullWhenNotApproved() {
        when(repository.findApprovedByUserId(userId)).thenReturn(Optional.empty());

        assertThat(service.getMembership(userId)).isNull();
    }

    @Test
    void branchAdminWithoutBranchIsFamilyHead() {
        UUID familyId = UUID.randomUUID();
        MemberVerification record = mock(MemberVerification.class);
        when(record.getFamilyId()).thenReturn(familyId);
        when(record.getRole()).thenReturn(MemberRole.BRANCH_ADMIN);
        when(repository.findApprovedByUserId(userId)).thenReturn(Optional.of(record));

        MembershipView view = service.getMembership(userId);

        assertThat(view.familyId()).isEqualTo(familyId);
        assertThat(view.isFamilyHead()).isTrue();
    }
}
