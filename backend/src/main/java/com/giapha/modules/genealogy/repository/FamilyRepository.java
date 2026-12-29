package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Family;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, UUID> {

    Optional<Family> findByIdAndDeletedAtIsNull(UUID id);

    /** Số người trên cây, kể cả người không có tài khoản. */
    @Query(value = "select count(*) from person where family_id = :familyId and deleted_at is null",
            nativeQuery = true)
    long countPersons(UUID familyId);

    /** Khóa dòng họ để hai lần đổi chi cha cùng lúc không tạo vòng lặp. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id = :id")
    Optional<Family> lockById(UUID id);
}
