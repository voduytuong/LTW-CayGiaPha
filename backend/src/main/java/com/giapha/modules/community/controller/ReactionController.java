package com.giapha.modules.community.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.community.dto.ReactionRequest;
import com.giapha.modules.community.dto.ReactionSummaryResponse;
import com.giapha.modules.community.service.ReactionService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cảm xúc bài viết (FR-68). Tên hàm trùng operationId trong docs/openapi/community-events.yaml. */
@RestController
@RequestMapping("/api/v1/posts/{id}/reactions")
public class ReactionController {

    private final ReactionService reactionService;

    public ReactionController(ReactionService reactionService) {
        this.reactionService = reactionService;
    }

    @PutMapping
    public ApiResponse<ReactionSummaryResponse> upsertReaction(
            @PathVariable UUID id,
            @Valid @RequestBody ReactionRequest request) {
        return ApiResponse.ok(reactionService.upsert(id, request));
    }

    @DeleteMapping
    public ApiResponse<Void> removeReaction(@PathVariable UUID id) {
        reactionService.remove(id);
        return ApiResponse.ok(null);
    }
}
