package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Branch;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BranchRepository extends JpaRepository<Branch, UUID> {

    Optional<Branch> findByIdAndDeletedAtIsNull(UUID id);

    List<Branch> findByFamilyIdAndDeletedAtIsNull(UUID familyId);

    List<Branch> findByIdInAndDeletedAtIsNull(Collection<UUID> ids);

    /** Chỉ lấy mã dòng họ, không nạp chi vào Hibernate, để khóa dòng họ trước rồi mới đọc chi. */
    @Query("select b.familyId from Branch b where b.id = :id and b.deletedAt is null")
    Optional<UUID> findFamilyId(UUID id);

    @Query(value = "select count(*) from person where branch_id = :branchId and deleted_at is null",
            nativeQuery = true)
    long countPersons(UUID branchId);

    @Query(value = "select count(*) from person where id = :personId and family_id = :familyId "
            + "and deleted_at is null", nativeQuery = true)
    long countPersonInFamily(UUID personId, UUID familyId);

    @Query(value = "select full_name from person where id = :personId and deleted_at is null",
            nativeQuery = true)
    Optional<String> findPersonName(UUID personId);

    @Query(value = "select count(*) from person where id = :personId and user_id is not null "
            + "and deleted_at is null", nativeQuery = true)
    long countAccountOfPerson(UUID personId);
}
