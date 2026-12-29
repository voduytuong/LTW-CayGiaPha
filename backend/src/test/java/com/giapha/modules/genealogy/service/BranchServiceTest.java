package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.genealogy.entity.Branch;
import com.giapha.modules.genealogy.repository.BranchRepository;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BranchServiceTest {

    @Test
    void subtreeContainsDescendantsOnly() {
        UUID familyId = UUID.randomUUID();
        Branch root = branch(familyId, null);
        Branch child = branch(familyId, root.getId());
        Branch grandChild = branch(familyId, child.getId());
        Branch other = branch(familyId, null);
        BranchRepository repository = mock(BranchRepository.class);
        when(repository.findByIdAndDeletedAtIsNull(root.getId())).thenReturn(Optional.of(root));
        when(repository.findByFamilyIdAndDeletedAtIsNull(familyId))
                .thenReturn(List.of(root, child, grandChild, other));

        assertThat(new BranchService(repository, mock(FamilyRepository.class), mock(MembershipQuery.class),
                mock(PermissionGuard.class), mock(AuditLogger.class)).getSubtreeIds(root.getId()))
                .containsExactlyInAnyOrder(root.getId(), child.getId(), grandChild.getId());
    }

    private static Branch branch(UUID familyId, UUID parentId) {
        Branch branch = mock(Branch.class);
        UUID id = UUID.randomUUID();
        when(branch.getId()).thenReturn(id);
        when(branch.getFamilyId()).thenReturn(familyId);
        when(branch.getParentBranchId()).thenReturn(parentId);
        return branch;
    }
}
