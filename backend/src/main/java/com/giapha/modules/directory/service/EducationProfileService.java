package com.giapha.modules.directory.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.directory.dto.EducationProfileRequest;
import com.giapha.modules.directory.dto.EducationProfileResponse;
import com.giapha.modules.directory.entity.EducationProfile;
import com.giapha.modules.directory.repository.EducationProfileRepository;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.modules.genealogy.api.PersonQuery.ProfileTarget;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EducationProfileService {
    public record UpdateResult(EducationProfileResponse profile, boolean created) {}

    private final EducationProfileRepository profiles;
    private final PersonQuery people;
    private final AuditLogger audit;

    public EducationProfileService(EducationProfileRepository profiles, PersonQuery people, AuditLogger audit) {
        this.profiles = profiles;
        this.people = people;
        this.audit = audit;
    }

    public EducationProfileResponse read(UUID personId) {
        ProfileTarget target = people.getProfileTarget(personId);
        if (!target.visible()) throw new ApiException(ErrorCode.NOT_FOUND_001);
        var profile = profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
                target.familyId(), personId).stream().findFirst().orElse(null);
        return response(personId, profile);
    }

    @Transactional
    public UpdateResult update(UUID personId, EducationProfileRequest request) {
        ProfileTarget target = people.lockProfileTarget(personId);
        if (!target.editable()) throw new ApiException(ErrorCode.PERM_001);
        var active = profiles.findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
                target.familyId(), personId);
        boolean created = active.isEmpty();
        EducationProfile profile;
        if (created) {
            profile = new EducationProfile(target.familyId(), personId, request.school(),
                    request.major(), request.degree(), request.graduationYear());
        } else {
            profile = active.get(0);
            for (int i = 1; i < active.size(); i++) active.get(i).softDelete();
            profile.replace(request.school(), request.major(), request.degree(), request.graduationYear());
        }
        profiles.saveAndFlush(profile);
        audit.log(AuditAction.EDUCATION_PROFILE_UPDATED, "EDUCATION_PROFILE", personId, target.familyId(), null);
        return new UpdateResult(response(personId, profile), created);
    }

    private static EducationProfileResponse response(UUID personId, EducationProfile profile) {
        return profile == null ? new EducationProfileResponse(null, null, null, null, personId)
                : new EducationProfileResponse(profile.getSchool(), profile.getMajor(), profile.getDegree(),
                        profile.getGraduationYear(), personId);
    }
}