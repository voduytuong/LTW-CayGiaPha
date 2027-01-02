package com.giapha.modules.community.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageRequests;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.community.dto.CommentRequest;
import com.giapha.modules.community.dto.CommentResponse;
import com.giapha.modules.community.service.CommentService;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Bình luận và trả lời bình luận một cấp cho bài viết (FR-67, FR-77, SRS-30).
 * Tên hàm trùng operationId trong docs/openapi/community-events.yaml.
 */
@RestController
@RequestMapping("/api/v1")
public class CommentController {

    private static final Map<String, String> SORT_COLUMNS = Map.of("createdAt", "createdAt");

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping("/posts/{id}/comments")
    public PageResponse<CommentResponse> listComments(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequests.of(page, size, "createdAt,asc", SORT_COLUMNS);
        return PageResponse.of(commentService.list(id, page, size));
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentResponse> createComment(
            @PathVariable UUID id,
            @Valid @RequestBody CommentRequest request) {
        return ApiResponse.ok(commentService.create(id, request));
    }

    @DeleteMapping("/comments/{id}")
    public ApiResponse<Void> deleteComment(@PathVariable UUID id) {
        commentService.delete(id);
        return ApiResponse.ok(null);
    }
}
