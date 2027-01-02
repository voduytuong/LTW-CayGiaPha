package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Media;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn tệp đính kèm; luôn lọc bản ghi chưa xóa mềm. */
public interface MediaRepository extends JpaRepository<Media, UUID> {

    Optional<Media> findByIdAndDeletedAtIsNull(UUID id);

    /** Khóa các tệp trước khi gắn, để hai bài đăng cùng lúc không nhận chung một ảnh. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Media m where m.id in :ids and m.deletedAt is null order by m.id")
    List<Media> findActiveForUpdate(@Param("ids") Collection<UUID> ids);

    List<Media> findByFamilyIdAndIdInAndDeletedAtIsNull(UUID familyId, Collection<UUID> ids);

    List<Media> findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
            UUID familyId, String ownerType, UUID ownerId);

    List<Media> findByFamilyIdAndOwnerTypeAndOwnerIdInAndDeletedAtIsNullOrderByCreatedAtAsc(
            UUID familyId, String ownerType, Collection<UUID> ownerIds);

    /** Tệp đã tải lên nhưng chưa gắn vào nội dung nào trước mốc thời gian cho trước (dọn tệp mồ côi). */
    List<Media> findByOwnerIdIsNullAndDeletedAtIsNullAndCreatedAtBefore(Instant createdBefore);
}
