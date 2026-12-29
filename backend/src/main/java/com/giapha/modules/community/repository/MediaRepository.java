package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Media;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Truy vấn tệp đính kèm; luôn lọc bản ghi chưa xóa mềm. */
public interface MediaRepository extends JpaRepository<Media, UUID> {

    Optional<Media> findByIdAndDeletedAtIsNull(UUID id);

    List<Media> findByFamilyIdAndIdInAndDeletedAtIsNull(UUID familyId, Collection<UUID> ids);

    List<Media> findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
            UUID familyId, String ownerType, UUID ownerId);

    List<Media> findByFamilyIdAndOwnerTypeAndOwnerIdInAndDeletedAtIsNullOrderByCreatedAtAsc(
            UUID familyId, String ownerType, Collection<UUID> ownerIds);
}
