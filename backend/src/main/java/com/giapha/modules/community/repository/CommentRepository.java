package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Comment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Truy vấn bình luận bài viết; luôn lọc bản ghi chưa xóa mềm. */
public interface CommentRepository extends JpaRepository<Comment, UUID> {

    Optional<Comment> findByIdAndDeletedAtIsNull(UUID id);

    Page<Comment> findByFamilyIdAndPostIdAndHiddenAtIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(
            UUID familyId, UUID postId, Pageable pageable);

    List<Comment> findByParentCommentIdAndDeletedAtIsNull(UUID parentCommentId);
}
