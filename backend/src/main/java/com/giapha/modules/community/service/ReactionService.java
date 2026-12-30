package com.giapha.modules.community.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.community.dto.ReactionRequest;
import com.giapha.modules.community.dto.ReactionSummaryResponse;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.Reaction;
import com.giapha.modules.community.entity.ReactionType;
import com.giapha.modules.community.repository.PostRepository;
import com.giapha.modules.community.repository.ReactionRepository;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thả, đổi và bỏ cảm xúc bài viết (FR-68).
 * Khóa bài bằng {@link PostRepository#findActiveForUpdate} với mức cô lập READ_COMMITTED để hai yêu cầu
 * gửi đồng thời từ cùng một người dùng không chèn trùng khóa duy nhất active_key và không gây lỗi 500.
 */
@Service
public class ReactionService {

    private final PostRepository postRepository;
    private final ReactionRepository reactionRepository;
    private final PermissionGuard guard;

    public ReactionService(PostRepository postRepository, ReactionRepository reactionRepository,
                           PermissionGuard guard) {
        this.postRepository = postRepository;
        this.reactionRepository = reactionRepository;
        this.guard = guard;
    }

    /** Thả cảm xúc mới hoặc đổi sang loại cảm xúc khác cho bài viết. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReactionSummaryResponse upsert(UUID postId, ReactionRequest request) {
        UUID userId = CurrentUser.require().userId();
        Post post = lockVisiblePost(postId);

        Optional<Reaction> existing = reactionRepository.findByPostIdAndUserIdAndDeletedAtIsNull(postId, userId);
        if (existing.isPresent()) {
            Reaction reaction = existing.get();
            if (reaction.getReactionType() != request.reactionType()) {
                reaction.changeType(request.reactionType());
                reactionRepository.saveAndFlush(reaction);
            }
        } else {
            reactionRepository.saveAndFlush(
                    new Reaction(post.getFamilyId(), postId, userId, request.reactionType()));
        }

        Map<ReactionType, Long> counts = countByType(post.getFamilyId(), postId);
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new ReactionSummaryResponse(postId, total, request.reactionType(),
                Collections.unmodifiableMap(counts));
    }

    /** Bỏ cảm xúc hiện tại trên bài viết (xóa mềm để active_key về NULL, cho phép thả lại sau). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void remove(UUID postId) {
        UUID userId = CurrentUser.require().userId();
        lockVisiblePost(postId);

        reactionRepository.findByPostIdAndUserIdAndDeletedAtIsNull(postId, userId).ifPresent(reaction -> {
            reaction.softDelete();
            reactionRepository.saveAndFlush(reaction);
        });
    }

    private Post lockVisiblePost(UUID postId) {
        Post post = postRepository.findActiveForUpdate(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        guard.requireMember(post.getFamilyId());
        if (post.isHidden()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        return post;
    }

    private Map<ReactionType, Long> countByType(UUID familyId, UUID postId) {
        Map<ReactionType, Long> counts = new LinkedHashMap<>();
        for (ReactionType type : ReactionType.values()) {
            counts.put(type, 0L);
        }
        for (Object[] row : reactionRepository.countByFamilyIdAndPostIdIn(familyId, List.of(postId))) {
            counts.put((ReactionType) row[1], ((Number) row[2]).longValue());
        }
        return counts;
    }
}
