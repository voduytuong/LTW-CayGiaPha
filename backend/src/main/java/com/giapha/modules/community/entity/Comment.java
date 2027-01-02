package com.giapha.modules.community.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Bình luận và trả lời bình luận một cấp dưới bài viết (FR-67, SRS-30). */
@Entity
@Table(name = "comment")
public class Comment extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "post_id", nullable = false, updatable = false)
    private UUID postId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    @Column(name = "parent_comment_id", updatable = false)
    private UUID parentCommentId;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "hidden_at")
    private Instant hiddenAt;

    protected Comment() {
    }

    public Comment(UUID familyId, UUID postId, UUID authorId, UUID parentCommentId, String content) {
        this.familyId = familyId;
        this.postId = postId;
        this.authorId = authorId;
        this.parentCommentId = parentCommentId;
        this.content = content;
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getPostId() {
        return postId;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public UUID getParentCommentId() {
        return parentCommentId;
    }

    public String getContent() {
        return content;
    }

    public Instant getHiddenAt() {
        return hiddenAt;
    }
}
