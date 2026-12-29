package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.entity.ReactionType;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Thông tin bài viết trả về theo schema PostResponse trong docs/openapi/community-events.yaml. */
public record PostResponse(
        UUID id,
        UUID familyId,
        UUID branchId,
        UUID authorId,
        String authorName,
        PostType postType,
        PostAudience audience,
        String content,
        List<MediaResponse> media,
        long commentCount,
        long reactionCount,
        ReactionType myReaction,
        Map<ReactionType, Long> reactionCounts,
        Instant createdAt) {
}
