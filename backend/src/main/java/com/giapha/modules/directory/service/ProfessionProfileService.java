package com.giapha.modules.directory.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.directory.dto.ProfessionProfileRequest;
import com.giapha.modules.directory.dto.ProfessionProfileResponse;
import com.giapha.modules.directory.entity.ProfessionProfile;
import com.giapha.modules.directory.repository.ProfessionProfileRepository;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.api.PersonQuery.ProfileTarget;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProfessionProfileService {
    public record UpdateResult(ProfessionProfileResponse profile, boolean created) {}

    private final ProfessionProfileRepository profiles;
    private final PersonQuery people;
    private final AuditLogger audit;

    public ProfessionProfileService(ProfessionProfileRepository profiles, PersonQuery people, AuditLogger audit) {
        this.profiles = profiles;
        this.people = people;
        this.audit = audit;
    }

    public ProfessionProfileResponse read(UUID personId) {
        ProfileTarget target = people.getProfileTarget(personId);
        if (!target.visible()) throw new ApiException(ErrorCode.NOT_FOUND_001);
        var profile = profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
                target.familyId(), personId).stream().findFirst().orElse(null);
        return response(personId, profile);
    }

    @Transactional
    public UpdateResult update(UUID personId, ProfessionProfileRequest request) {
        ProfileTarget target = people.lockProfileTarget(personId);
        if (!target.editable()) throw new ApiException(ErrorCode.PERM_001);
        var active = profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
                target.familyId(), personId);
        boolean created = active.isEmpty();
        ProfessionProfile profile;
        if (created) {
            profile = new ProfessionProfile(target.familyId(), personId, request.profession(),
                    request.jobTitle(), request.workplace(), request.field());
        } else {
            profile = active.get(0);
            for (int i = 1; i < active.size(); i++) active.get(i).softDelete();
            profile.replace(request.profession(), request.jobTitle(), request.workplace(), request.field());
        }
        profiles.saveAndFlush(profile);
        audit.log(AuditAction.PROFESSION_PROFILE_UPDATED, "PROFESSION_PROFILE", personId, target.familyId(), null);
        return new UpdateResult(response(personId, profile), created);
    }

    private static ProfessionProfileResponse response(UUID personId, ProfessionProfile profile) {
        return profile == null ? new ProfessionProfileResponse(null, null, null, null, personId)
                : new ProfessionProfileResponse(profile.getProfession(), profile.getJobTitle(),
                        profile.getWorkplace(), profile.getField(), personId);
    }
}