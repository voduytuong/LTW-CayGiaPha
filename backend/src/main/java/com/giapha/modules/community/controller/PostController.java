package com.giapha.modules.community.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.common.web.PageResponse;
import com.giapha.modules.community.dto.PostRequest;
import com.giapha.modules.community.dto.PostResponse;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.service.PostService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Bảng tin dòng họ (FR-65). Tên hàm trùng operationId trong docs/openapi/community-events.yaml. */
@RestController
@RequestMapping("/api/v1/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping
    public PageResponse<PostResponse> listPosts(
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) PostAudience audience,
            @RequestParam(required = false) PostType postType,
            @RequestParam(required = false) UUID familyId,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Số trang phải lớn hơn hoặc bằng 0")
            @Max(value = 1_000_000, message = "Số trang quá lớn") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Kích thước trang tối thiểu là 1")
            @Max(value = 100, message = "Kích thước trang tối đa là 100") int size) {
        return PageResponse.of(postService.list(postType, audience, branchId, familyId, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostResponse> createPost(
            @Valid @RequestBody PostRequest request,
            @RequestParam(required = false) UUID familyId) {
        return ApiResponse.ok(postService.create(request, familyId));
    }

    @GetMapping("/{id}")
    public ApiResponse<PostResponse> getPost(@PathVariable UUID id) {
        return ApiResponse.ok(postService.get(id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<PostResponse> updatePost(@PathVariable UUID id,
                                                @Valid @RequestBody PostRequest request) {
        return ApiResponse.ok(postService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deletePost(@PathVariable UUID id) {
        postService.delete(id);
        return ApiResponse.ok(null);
    }
}
