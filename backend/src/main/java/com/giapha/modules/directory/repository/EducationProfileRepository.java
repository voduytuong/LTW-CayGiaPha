package com.giapha.modules.directory.repository;

import com.giapha.modules.directory.entity.EducationProfile;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EducationProfileRepository extends JpaRepository<EducationProfile, UUID> {
    List<EducationProfile> findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
            UUID familyId, UUID personId);
}