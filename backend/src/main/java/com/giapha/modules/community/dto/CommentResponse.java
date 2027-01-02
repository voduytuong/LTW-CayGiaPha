package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.Comment;
import java.time.Instant;
import java.util.UUID;

/** Bình luận trả về theo schema CommentResponse trong docs/openapi/community-events.yaml. */
public record CommentResponse(
        UUID id,
        UUID postId,
        UUID parentCommentId,
        UUID authorId,
        String authorName,
        String content,
        Instant createdAt) {

    public static CommentResponse from(Comment comment, String authorName) {
        return new CommentResponse(
                comment.getId(),
                comment.getPostId(),
                comment.getParentCommentId(),
                comment.getAuthorId(),
                authorName,
                comment.getContent(),
                comment.getCreatedAt());
    }
}
