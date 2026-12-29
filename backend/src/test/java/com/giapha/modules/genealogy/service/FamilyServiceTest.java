package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipCommand;
import com.giapha.modules.genealogy.repository.FamilyRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FamilyServiceTest {

    @Test
    void missingFamilyThrows() {
        FamilyRepository repository = mock(FamilyRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new FamilyService(repository, mock(MembershipCommand.class),
                mock(PermissionGuard.class), mock(AuditLogger.class)).getFamily(id))
                .isInstanceOf(ApiException.class);
    }
}
