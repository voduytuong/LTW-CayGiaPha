package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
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
import org.springframework.data.repository.query.Param;

/** Truy vấn bài viết bảng tin; luôn lọc bản ghi chưa xóa mềm. */
public interface PostRepository extends JpaRepository<Post, UUID> {

    Optional<Post> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Khóa bài tới hết giao dịch rồi mới đọc, dùng trước khi sửa hoặc xóa. Hibernate ghi lại mọi cột, nên bản đọc cũ
     * sẽ làm bài vừa bị xóa hoặc bị ẩn hiện trở lại.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :id and p.deletedAt is null")
    Optional<Post> findActiveForUpdate(@Param("id") UUID id);

    long countByFamilyIdAndDeletedAtIsNullAndHiddenAtIsNull(UUID familyId);

    @Query("""
            select p from Post p
            where p.familyId = :familyId
              and p.deletedAt is null
              and p.hiddenAt is null
              and (:postType is null or p.postType = :postType)
              and (:audience is null or p.audience = :audience)
              and (:branchId is null or p.branchId = :branchId)
            order by p.createdAt desc, p.id desc
            """)
    Page<Post> findVisiblePosts(
            @Param("familyId") UUID familyId,
            @Param("postType") PostType postType,
            @Param("audience") PostAudience audience,
            @Param("branchId") UUID branchId,
            Pageable pageable);

    @Query(value = """
            SELECT post_id, COUNT(*)
            FROM comment
            WHERE family_id = :familyId
              AND post_id IN (:postIds)
              AND deleted_at IS NULL
              AND hidden_at IS NULL
            GROUP BY post_id
            """, nativeQuery = true)
    List<Object[]> countVisibleCommentsByPostIds(
            @Param("familyId") String familyId,
            @Param("postIds") Collection<String> postIds);
}
