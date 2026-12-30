package com.giapha.modules.community.dto;

import com.giapha.modules.community.entity.ReactionType;
import jakarta.validation.constraints.NotNull;

/** Dữ liệu thả hoặc đổi cảm xúc trên bài viết (FR-68). */
public record ReactionRequest(
        @NotNull(message = "Vui lòng chọn loại cảm xúc")
        ReactionType reactionType) {
}
