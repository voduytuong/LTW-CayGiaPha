package com.giapha.modules.community.entity;

import com.giapha.common.audit.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Cảm xúc của thành viên trên một bài viết (FR-68, SRS-29).
 * Cột sinh active_key trong bảng reaction do MySQL tự tính để bảo đảm mỗi người chỉ có 1 cảm xúc còn hiệu lực.
 */
@Entity
@Table(name = "reaction")
public class Reaction extends BaseEntity {

    @Column(name = "family_id", nullable = false, updatable = false)
    private UUID familyId;

    @Column(name = "post_id", nullable = false, updatable = false)
    private UUID postId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reaction_type", nullable = false, length = 20)
    private ReactionType reactionType;

    protected Reaction() {
    }

    public Reaction(UUID familyId, UUID postId, UUID userId, ReactionType reactionType) {
        this.familyId = familyId;
        this.postId = postId;
        this.userId = userId;
        this.reactionType = reactionType;
    }

    public void changeType(ReactionType reactionType) {
        this.reactionType = reactionType;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public UUID getPostId() {
        return postId;
    }

    public UUID getUserId() {
        return userId;
    }

    public ReactionType getReactionType() {
        return reactionType;
    }
}
