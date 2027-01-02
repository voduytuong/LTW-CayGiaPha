package com.giapha.modules.directory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.directory.dto.ProfessionProfileRequest;
import com.giapha.modules.directory.entity.ProfessionProfile;
import com.giapha.modules.directory.repository.ProfessionProfileRepository;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.api.PersonQuery.ProfileTarget;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProfessionProfileServiceTest {
    private final UUID personId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();

    @Mock private ProfessionProfileRepository profiles;
    @Mock private PersonQuery people;
    @Mock private AuditLogger audit;
    private ProfessionProfileService service;

    @BeforeEach
    void setUp() {
        service = new ProfessionProfileService(profiles, people, audit);
    }

    @Test
    void createsProfileForEditableTarget() {
        when(people.lockProfileTarget(personId))
                .thenReturn(new ProfileTarget(personId, familyId, null, true, true));
        when(profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(familyId, personId))
                .thenReturn(List.of());
        when(profiles.saveAndFlush(any(ProfessionProfile.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.update(personId,
                new ProfessionProfileRequest("  Giáo viên ", "Tổ trưởng", "Trường An Bình", "Giáo dục"));

        assertThat(result.created()).isTrue();
        assertThat(result.profile().profession()).isEqualTo("Giáo viên");
        assertThat(result.profile().personId()).isEqualTo(personId);
        verify(audit).log(AuditAction.PROFESSION_PROFILE_UPDATED, "PROFESSION_PROFILE", personId, familyId, null);
    }

    @Test
    void rejectsUpdateWhenTargetIsLinkedToAnotherAccount() {
        when(people.lockProfileTarget(personId))
                .thenReturn(new ProfileTarget(personId, familyId, null, true, false));

        assertThatThrownBy(() -> service.update(personId,
                new ProfessionProfileRequest("Giáo viên", null, null, null)))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.PERM_001);

        verifyNoInteractions(profiles, audit);
    }

    @Test
    void hidesProfileFromMembersWhoCannotSeeThePerson() {
        when(people.getProfileTarget(personId))
                .thenReturn(new ProfileTarget(personId, familyId, null, false, false));

        assertThatThrownBy(() -> service.read(personId))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.NOT_FOUND_001);

        verifyNoInteractions(profiles);
    }
}