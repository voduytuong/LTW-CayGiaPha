package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.genealogy.dto.FamilyResponse;
import com.giapha.modules.genealogy.dto.FamilyUpdateRequest;
import com.giapha.modules.genealogy.entity.Family;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FamilyServiceTest {

    private final FamilyRepository repository = mock(FamilyRepository.class);
    private final PermissionGuard guard = mock(PermissionGuard.class);
    private final AuditLogger auditLogger = mock(AuditLogger.class);
    private final FamilyService service = new FamilyService(repository, mock(MembershipQuery.class),
            mock(MembershipCommand.class), guard, auditLogger);
    private final UUID familyId = UUID.randomUUID();
    private final Family family = new Family("Họ Nguyễn", "Mô tả cũ");

    @Test
    void missingFamilyIsNotFound() {
        when(repository.findByIdAndDeletedAtIsNull(familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getFamily(familyId)).isInstanceOf(ApiException.class);
    }

    @Test
    void updateKeepsOmittedFieldAndIsAudited() {
        when(repository.findByIdAndDeletedAtIsNull(familyId)).thenReturn(Optional.of(family));
        when(repository.saveAndFlush(family)).thenReturn(family);

        FamilyResponse response = service.update(familyId, new FamilyUpdateRequest("  Họ Lê ", null));

        assertThat(response.name()).isEqualTo("Họ Lê");
        assertThat(response.description()).isEqualTo("Mô tả cũ");
        verify(auditLogger).log(AuditAction.FAMILY_UPDATED, "FAMILY", familyId, familyId, null);
    }

    @Test
    void deniedUpdateChangesNothing() {
        when(repository.findByIdAndDeletedAtIsNull(familyId)).thenReturn(Optional.of(family));
        doThrow(new ApiException(ErrorCode.PERM_001)).when(guard).requireFamilyAdmin(familyId);

        assertThatThrownBy(() -> service.update(familyId, new FamilyUpdateRequest("Họ Lê", null)))
                .isInstanceOf(ApiException.class);

        assertThat(family.getName()).isEqualTo("Họ Nguyễn");
        verify(repository, never()).saveAndFlush(any());
    }
}
