package com.giapha.modules.genealogy.repository;

import com.giapha.modules.genealogy.entity.Family;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface FamilyRepository extends JpaRepository<Family, UUID> {

    Optional<Family> findByIdAndDeletedAtIsNull(UUID id);

    Page<Family> findByDeletedAtIsNull(Pageable pageable);

    List<Family> findByIdInAndDeletedAtIsNull(Collection<UUID> ids);

    /** Số người trên cây, kể cả người không có tài khoản. */
    @Query(value = "select count(*) from person where family_id = :familyId and deleted_at is null",
            nativeQuery = true)
    long countPersons(UUID familyId);

    /** Khóa dòng họ để các lần thêm, sửa, xóa chi chạy lần lượt, không tạo vòng lặp chi. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Family f where f.id = :id and f.deletedAt is null")
    Optional<Family> lockById(UUID id);
}
