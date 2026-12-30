package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.ReactionType;
import java.util.Map;
import java.util.UUID;

/** Tổng hợp cảm xúc bài viết trả về sau khi thả hoặc đổi cảm xúc (FR-68). */
public record ReactionSummaryResponse(
        UUID postId,
        long total,
        ReactionType myReaction,
        Map<ReactionType, Long> reactionCounts) {
}
