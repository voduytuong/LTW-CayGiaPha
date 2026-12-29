package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Reaction;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn cảm xúc bài viết; luôn lọc bản ghi chưa xóa mềm. */
public interface ReactionRepository extends JpaRepository<Reaction, UUID> {

    Optional<Reaction> findByPostIdAndUserIdAndDeletedAtIsNull(UUID postId, UUID userId);

    @Query("""
            select r.postId, r.reactionType, count(r)
            from Reaction r
            where r.familyId = :familyId
              and r.postId in :postIds
              and r.deletedAt is null
            group by r.postId, r.reactionType
            """)
    List<Object[]> countByFamilyIdAndPostIdIn(
            @Param("familyId") UUID familyId,
            @Param("postIds") Collection<UUID> postIds);

    List<Reaction> findByFamilyIdAndPostIdInAndUserIdAndDeletedAtIsNull(
            UUID familyId, Collection<UUID> postIds, UUID userId);
}
