package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Family;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, UUID> {

    Optional<Family> findByIdAndDeletedAtIsNull(UUID id);

    /** Số người trên cây, kể cả người không có tài khoản. */
    @Query(value = "select count(*) from person where family_id = :familyId and deleted_at is null",
            nativeQuery = true)
    long countPersons(UUID familyId);
}
