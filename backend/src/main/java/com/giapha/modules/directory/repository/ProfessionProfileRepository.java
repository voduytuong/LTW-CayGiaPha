package com.giapha.modules.directory.repository;

import com.giapha.modules.directory.entity.ProfessionProfile;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfessionProfileRepository extends JpaRepository<ProfessionProfile, UUID> {
    List<ProfessionProfile> findByFamilyIdAndPersonIdAndDeletedAtIsNullOrderByUpdatedAtDescIdAsc(
            UUID familyId, UUID personId);
}