package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Branch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, UUID> {

    Optional<Branch> findByIdAndDeletedAtIsNull(UUID id);

    List<Branch> findByFamilyIdAndDeletedAtIsNull(UUID familyId);
}
