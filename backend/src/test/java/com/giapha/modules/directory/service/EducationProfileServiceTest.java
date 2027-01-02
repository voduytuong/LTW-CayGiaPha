package com.giapha.modules.directory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.modules.directory.dto.EducationProfileRequest;
import com.giapha.modules.directory.entity.EducationProfile;
import com.giapha.modules.directory.repository.EducationProfileRepository;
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
class EducationProfileServiceTest {
    private final UUID personId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();

    @Mock private EducationProfileRepository profiles;
    @Mock private PersonQuery people;
    @Mock private AuditLogger audit;
    private EducationProfileService service;

    @BeforeEach
    void setUp() {
        service = new EducationProfileService(profiles, people, audit);
    }

    @Test
    void createsProfileWithGraduationYear() {
        when(people.lockProfileTarget(personId))
                .thenReturn(new ProfileTarget(personId, familyId, null, true, true));
        when(profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(familyId, personId))
                .thenReturn(List.of());
        when(profiles.saveAndFlush(any(EducationProfile.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.update(personId,
                new EducationProfileRequest("Đại học An Bình", "Sư phạm", "Cử nhân", 1992));

        assertThat(result.created()).isTrue();
        assertThat(result.profile().graduationYear()).isEqualTo(1992);
        verify(audit).log(AuditAction.EDUCATION_PROFILE_UPDATED, "EDUCATION_PROFILE", personId, familyId, null);
    }
}