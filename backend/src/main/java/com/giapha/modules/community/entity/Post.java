package com.giapha.modules.community.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Bài viết trên bảng tin dòng họ (FR-65, FR-66, SRS-29). */
@Entity
@Table(name = "post")
public class Post extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private UUID authorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "post_type", nullable = false, length = 20)
    private PostType postType;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience", nullable = false, length = 20)
    private PostAudience audience;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "hidden_at")
    private Instant hiddenAt;

    protected Post() {
    }

    public Post(UUID familyId, UUID branchId, UUID authorId, PostType postType,
                PostAudience audience, String content) {
        this.familyId = familyId;
        this.branchId = branchId;
        this.authorId = authorId;
        this.postType = postType;
        this.audience = audience;
        this.content = content;
    }

    /** Tác giả cập nhật nội dung, loại bài hoặc phạm vi xem. */
    public void edit(PostType postType, PostAudience audience, UUID branchId, String content) {
        this.postType = postType;
        this.audience = audience;
        this.branchId = branchId;
        this.content = content;
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public UUID getAuthorId() {
        return authorId;
    }

    public PostType getPostType() {
        return postType;
    }

    public PostAudience getAudience() {
        return audience;
    }

    public String getContent() {
        return content;
    }

    public Instant getHiddenAt() {
        return hiddenAt;
    }
}
