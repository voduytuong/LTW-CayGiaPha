package com.giapha.modules.community.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.community.api.PostQuery;
import com.giapha.modules.community.dto.MediaResponse;
import com.giapha.modules.community.dto.PostRequest;
import com.giapha.modules.community.dto.PostResponse;
import com.giapha.modules.community.entity.Media;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.entity.Reaction;
import com.giapha.modules.community.entity.ReactionType;
import com.giapha.modules.community.repository.MediaRepository;
import com.giapha.modules.community.repository.PostRepository;
import com.giapha.modules.community.repository.ReactionRepository;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nghiệp vụ bài viết bảng tin dòng họ (FR-65).
 * Kiểm tra quyền theo SRS-06/FR-08, kiểm quyền sở hữu ảnh đính kèm và nạp theo lô tránh truy vấn N+1.
 */
@Service
public class PostService implements PostQuery {

    private static final String OWNER_TYPE_POST = "POST";
    private static final String FALLBACK_AUTHOR_NAME = "Thành viên";

    private final PostRepository postRepository;
    private final MediaRepository mediaRepository;
    private final ReactionRepository reactionRepository;
    private final MembershipQuery memberships;
    private final UserQuery users;
    private final FamilyQuery families;
    private final PermissionGuard guard;
    private final AuditLogger auditLogger;

    public PostService(PostRepository postRepository, MediaRepository mediaRepository,
                       ReactionRepository reactionRepository, MembershipQuery memberships,
                       UserQuery users, FamilyQuery families,
                       PermissionGuard guard, AuditLogger auditLogger) {
        this.postRepository = postRepository;
        this.mediaRepository = mediaRepository;
        this.reactionRepository = reactionRepository;
        this.memberships = memberships;
        this.users = users;
        this.families = families;
        this.guard = guard;
        this.auditLogger = auditLogger;
    }

    /** Danh sách bài viết hiển thị của dòng họ; nạp tên tác giả, ảnh, cảm xúc và số bình luận theo lô. */
    @Transactional(readOnly = true)
    public Page<PostResponse> list(PostType postType, PostAudience audience, UUID branchId,
                                   UUID requestedFamilyId, int page, int size) {
        CallerContext caller = resolveCaller(requestedFamilyId);
        guard.requireMember(caller.familyId());

        Page<Post> posts = postRepository.findVisiblePosts(
                caller.familyId(), postType, audience, branchId, PageRequest.of(page, size));
        if (posts.isEmpty()) {
            return posts.map(p -> toResponse(p, FALLBACK_AUTHOR_NAME, List.of(), 0L, null, emptyReactionCounts()));
        }

        List<Post> content = posts.getContent();
        PageEnrichment enrichment = enrich(caller.familyId(), caller.userId(), content);
        return posts.map(post -> toResponse(post, enrichment));
    }

    /** Xem chi tiết một bài viết; kiểm quyền theo family_id của chính bài đã lưu (SRS-06). */
    @Transactional(readOnly = true)
    public PostResponse get(UUID postId) {
        UUID callerId = CurrentUser.require().userId();
        Post post = findActive(postId);
        guard.requireMember(post.getFamilyId());
        if (post.isHidden()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        PageEnrichment enrichment = enrich(post.getFamilyId(), callerId, List.of(post));
        return toResponse(post, enrichment);
    }

    /** Đăng bài viết mới (FR-65); bài NEWS chỉ dành cho Trưởng chi, Trưởng họ hoặc Quản trị viên. */
    @Transactional
    public PostResponse create(PostRequest request, UUID requestedFamilyId) {
        CallerContext caller = resolveCaller(requestedFamilyId);
        guard.requireMember(caller.familyId());

        PostType postType = request.postType() != null ? request.postType() : PostType.NORMAL;
        checkSupportedAudience(request.audience());
        if (postType == PostType.NEWS) {
            UUID scopeBranchId = caller.membership() != null ? caller.membership().branchId() : null;
            guard.requireManager(caller.familyId(), scopeBranchId);
        }

        List<Media> validatedMedia = loadAndValidateMedia(
                caller.familyId(), caller.userId(), null, request.mediaIds());

        Post saved = postRepository.saveAndFlush(new Post(
                caller.familyId(),
                null,
                caller.userId(),
                postType,
                request.audience(),
                request.content().trim()));

        if (!validatedMedia.isEmpty()) {
            for (Media media : validatedMedia) {
                media.attachTo(OWNER_TYPE_POST, saved.getId());
            }
            mediaRepository.saveAllAndFlush(validatedMedia);
        }

        auditLogger.log(AuditAction.POST_CREATED, OWNER_TYPE_POST, saved.getId(), caller.familyId(),
                Map.of("postType", postType.name(), "audience", request.audience().name()));

        PageEnrichment enrichment = enrich(caller.familyId(), caller.userId(), List.of(saved));
        return toResponse(saved, enrichment);
    }

    /** Sửa bài viết (chỉ tác giả – FR-65). */
    @Transactional
    public PostResponse update(UUID postId, PostRequest request) {
        AuthenticatedUser caller = CurrentUser.require();
        Post post = lockActive(postId);
        guard.requireMember(post.getFamilyId());
        if (!post.getAuthorId().equals(caller.userId())) {
            throw new ApiException(ErrorCode.PERM_001);
        }
        if (post.isHidden()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }

        PostType nextType = request.postType() != null ? request.postType() : post.getPostType();
        checkSupportedAudience(request.audience());
        if (nextType == PostType.NEWS) {
            MembershipView membership = memberships.getMembership(caller.userId());
            UUID scopeBranchId = membership != null ? membership.branchId() : null;
            guard.requireManager(post.getFamilyId(), scopeBranchId);
        }

        if (request.mediaIds() != null) {
            reconcileMedia(post, caller.userId(), request.mediaIds());
        }

        post.edit(nextType, request.audience(), null, request.content().trim());
        Post saved = postRepository.saveAndFlush(post);
        auditLogger.log(AuditAction.POST_UPDATED, OWNER_TYPE_POST, saved.getId(), saved.getFamilyId(), null);

        PageEnrichment enrichment = enrich(saved.getFamilyId(), caller.userId(), List.of(saved));
        return toResponse(saved, enrichment);
    }

    /** Xóa mềm bài viết cùng ảnh của bài (tác giả hoặc người quản lý dòng họ/chi – FR-65). */
    @Transactional
    public void delete(UUID postId) {
        UUID callerId = CurrentUser.require().userId();
        Post post = lockActive(postId);
        guard.requireMember(post.getFamilyId());
        if (!post.getAuthorId().equals(callerId)) {
            guard.requireManager(post.getFamilyId(), post.getBranchId());
        }
        post.softDelete();
        postRepository.saveAndFlush(post);
        List<Media> images = mediaRepository
                .findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
                        post.getFamilyId(), OWNER_TYPE_POST, post.getId());
        images.forEach(Media::softDelete);
        mediaRepository.saveAll(images);
        auditLogger.log(AuditAction.POST_DELETED, OWNER_TYPE_POST, post.getId(), post.getFamilyId(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public PostView getPost(UUID postId) {
        Post p = findActive(postId);
        return new PostView(p.getId(), p.getFamilyId(), p.getBranchId(), p.getAuthorId(), p.getCreatedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public long countVisibleByFamily(UUID familyId) {
        return postRepository.countByFamilyIdAndDeletedAtIsNullAndHiddenAtIsNull(familyId);
    }

    private void reconcileMedia(Post post, UUID callerId, List<UUID> requestedIds) {
        List<Media> validated = loadAndValidateMedia(post.getFamilyId(), callerId, post.getId(), requestedIds);
        Set<UUID> keepIds = new LinkedHashSet<>();
        for (Media media : validated) {
            keepIds.add(media.getId());
            if (!post.getId().equals(media.getOwnerId())) {
                media.attachTo(OWNER_TYPE_POST, post.getId());
            }
        }
        List<Media> existing = mediaRepository
                .findByFamilyIdAndOwnerTypeAndOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(
                        post.getFamilyId(), OWNER_TYPE_POST, post.getId());
        List<Media> toSave = new ArrayList<>(validated);
        for (Media oldMedia : existing) {
            if (!keepIds.contains(oldMedia.getId())) {
                oldMedia.softDelete();
                toSave.add(oldMedia);
            }
        }
        if (!toSave.isEmpty()) {
            mediaRepository.saveAllAndFlush(toSave);
        }
    }

    /**
     * Kiểm tra mỗi ảnh đính kèm: tồn tại, cùng dòng họ, là ảnh, do chính người đăng tải lên
     * và chưa gắn cho nội dung khác.
     */
    private List<Media> loadAndValidateMedia(UUID familyId, UUID callerId, UUID currentPostId,
                                             List<UUID> mediaIds) {
        if (mediaIds == null || mediaIds.isEmpty()) {
            return List.of();
        }
        Set<UUID> uniqueIds = new LinkedHashSet<>();
        for (UUID id : mediaIds) {
            if (id == null) {
                throw ApiException.invalidField("mediaIds", "Danh sách tệp ảnh không hợp lệ");
            }
            uniqueIds.add(id);
        }

        Map<UUID, Media> found = new HashMap<>();
        for (Media media : mediaRepository.findActiveForUpdate(uniqueIds)) {
            found.put(media.getId(), media);
        }

        List<Media> validated = new ArrayList<>(uniqueIds.size());
        for (UUID id : uniqueIds) {
            Media media = found.get(id);
            if (media == null) {
                throw ApiException.invalidField("mediaIds", "Không tìm thấy tệp ảnh đính kèm");
            }
            if (!familyId.equals(media.getFamilyId())) {
                throw new ApiException(ErrorCode.PERM_001);
            }
            if (!callerId.equals(media.getCreatedBy())) {
                throw new ApiException(ErrorCode.PERM_001);
            }
            if (media.getMimeType() == null || !media.getMimeType().startsWith("image/")) {
                throw ApiException.invalidField("mediaIds", "Bài viết chỉ được đính kèm tệp ảnh");
            }
            if (media.getOwnerId() != null && !media.getOwnerId().equals(currentPostId)) {
                throw ApiException.invalidField("mediaIds", "Tệp ảnh đã được gắn cho nội dung khác");
            }
            validated.add(media);
        }
        return validated;
    }

    /** Tuần 2 chưa lọc đối tượng BRANCH/DESCENDANTS (FR-66, tuần 3): từ chối 400 để không lộ bài ra cả họ. */
    private static void checkSupportedAudience(PostAudience audience) {
        if (audience != PostAudience.FAMILY) {
            throw ApiException.invalidField(
                    "audience", "Chế độ chỉ chi họ hoặc con cháu sẽ hỗ trợ ở tuần 3; hiện chỉ hỗ trợ Cả dòng họ");
        }
    }

    private CallerContext resolveCaller(UUID requestedFamilyId) {
        AuthenticatedUser user = CurrentUser.require();
        if (user.isSystemAdmin()) {
            if (requestedFamilyId == null) {
                throw ApiException.invalidField("familyId", "Quản trị viên cần chọn dòng họ");
            }
            UUID familyId = families.getFamily(requestedFamilyId).id();
            return new CallerContext(user.userId(), familyId, null);
        }
        MembershipView membership = memberships.getMembership(user.userId());
        if (membership == null) {
            throw new ApiException(ErrorCode.PERM_002);
        }
        return new CallerContext(user.userId(), membership.familyId(), membership);
    }

    private PageEnrichment enrich(UUID familyId, UUID viewerId, List<Post> posts) {
        Set<UUID> authorIds = new LinkedHashSet<>();
        List<UUID> postIds = new ArrayList<>(posts.size());
        List<String> postIdStrings = new ArrayList<>(posts.size());
        for (Post post : posts) {
            authorIds.add(post.getAuthorId());
            postIds.add(post.getId());
            postIdStrings.add(post.getId().toString());
        }

        Map<UUID, String> authorNames = users.getFullNames(authorIds);

        Map<UUID, List<MediaResponse>> mediaByPost = new HashMap<>();
        for (Media media : mediaRepository
                .findByFamilyIdAndOwnerTypeAndOwnerIdInAndDeletedAtIsNullOrderByCreatedAtAsc(
                        familyId, OWNER_TYPE_POST, postIds)) {
            mediaByPost.computeIfAbsent(media.getOwnerId(), key -> new ArrayList<>())
                    .add(MediaResponse.from(media));
        }

        Map<UUID, Map<ReactionType, Long>> reactionCountsByPost = new HashMap<>();
        for (Object[] row : reactionRepository.countByFamilyIdAndPostIdIn(familyId, postIds)) {
            UUID postId = (UUID) row[0];
            ReactionType type = (ReactionType) row[1];
            long count = ((Number) row[2]).longValue();
            reactionCountsByPost.computeIfAbsent(postId, key -> emptyReactionCounts()).put(type, count);
        }

        Map<UUID, ReactionType> myReactionsByPost = new HashMap<>();
        for (Reaction reaction : reactionRepository
                .findByFamilyIdAndPostIdInAndUserIdAndDeletedAtIsNull(familyId, postIds, viewerId)) {
            myReactionsByPost.put(reaction.getPostId(), reaction.getReactionType());
        }

        Map<UUID, Long> commentCountsByPost = new HashMap<>();
        for (Object[] row : postRepository.countVisibleCommentsByPostIds(familyId.toString(), postIdStrings)) {
            UUID postId = UUID.fromString(row[0].toString());
            long count = ((Number) row[1]).longValue();
            commentCountsByPost.put(postId, count);
        }

        return new PageEnrichment(authorNames, mediaByPost, reactionCountsByPost,
                myReactionsByPost, commentCountsByPost);
    }

    private static PostResponse toResponse(Post post, PageEnrichment enrichment) {
        String authorName = enrichment.authorNames().getOrDefault(post.getAuthorId(), FALLBACK_AUTHOR_NAME);
        List<MediaResponse> media = enrichment.mediaByPost().getOrDefault(post.getId(), List.of());
        long commentCount = enrichment.commentCountsByPost().getOrDefault(post.getId(), 0L);
        ReactionType myReaction = enrichment.myReactionsByPost().get(post.getId());
        Map<ReactionType, Long> counts = enrichment.reactionCountsByPost()
                .getOrDefault(post.getId(), emptyReactionCounts());
        return toResponse(post, authorName, media, commentCount, myReaction, counts);
    }

    private static PostResponse toResponse(Post post, String authorName, List<MediaResponse> media,
                                           long commentCount, ReactionType myReaction,
                                           Map<ReactionType, Long> counts) {
        long totalReactions = 0L;
        for (long count : counts.values()) {
            totalReactions += count;
        }
        return new PostResponse(
                post.getId(),
                post.getFamilyId(),
                post.getBranchId(),
                post.getAuthorId(),
                authorName,
                post.getPostType(),
                post.getAudience(),
                post.getContent(),
                media,
                commentCount,
                totalReactions,
                myReaction,
                Collections.unmodifiableMap(counts),
                post.getCreatedAt());
    }

    private static Map<ReactionType, Long> emptyReactionCounts() {
        Map<ReactionType, Long> counts = new LinkedHashMap<>();
        for (ReactionType type : ReactionType.values()) {
            counts.put(type, 0L);
        }
        return counts;
    }

    private Post findActive(UUID postId) {
        return postRepository.findByIdAndDeletedAtIsNull(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    /** Như {@link #findActive} nhưng giữ khóa tới hết giao dịch, dùng khi sắp ghi. */
    private Post lockActive(UUID postId) {
        return postRepository.findActiveForUpdate(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }

    private record CallerContext(UUID userId, UUID familyId, MembershipView membership) {
    }

    private record PageEnrichment(
            Map<UUID, String> authorNames,
            Map<UUID, List<MediaResponse>> mediaByPost,
            Map<UUID, Map<ReactionType, Long>> reactionCountsByPost,
            Map<UUID, ReactionType> myReactionsByPost,
            Map<UUID, Long> commentCountsByPost) {
    }
}
