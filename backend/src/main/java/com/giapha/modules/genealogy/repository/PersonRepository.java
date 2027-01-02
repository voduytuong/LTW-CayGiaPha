package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Person;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface PersonRepository extends JpaRepository<Person, UUID>, JpaSpecificationExecutor<Person> {
    Optional<Person> findByIdAndDeletedAtIsNull(UUID id);

    Optional<Person> findByUserIdAndDeletedAtIsNull(UUID userId);

    @Query("select p.familyId from Person p where p.id = :id and p.deletedAt is null")
    Optional<UUID> findFamilyId(UUID id);

    List<Person> findByFamilyIdAndDeletedAtIsNullOrderBySearchNameAscIdAsc(UUID familyId);

    List<Person> findByFamilyIdAndSearchNameAndUserIdIsNullAndDeletedAtIsNullOrderByIdAsc(
            UUID familyId, String searchName);
}
