package com.giapha.modules.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.community.dto.ReactionRequest;
import com.giapha.modules.community.dto.ReactionSummaryResponse;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.entity.Reaction;
import com.giapha.modules.community.entity.ReactionType;
import com.giapha.modules.community.repository.PostRepository;
import com.giapha.modules.community.repository.ReactionRepository;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Kiểm thử đơn vị cho ReactionService: thả, đổi, bỏ cảm xúc và kiểm quyền (FR-68). */
class ReactionServiceTest {

    private final PostRepository postRepository = mock(PostRepository.class);
    private final ReactionRepository reactionRepository = mock(ReactionRepository.class);
    private final PermissionGuard guard = mock(PermissionGuard.class);
    private final ReactionService service = new ReactionService(postRepository, reactionRepository, guard);

    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();
    private final UUID postId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        AuthenticatedUser caller = new AuthenticatedUser(userId, UUID.randomUUID(), Set.of("MEMBER"));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(caller, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void upsert_newReaction_locksPostInsertsAndReturnsCounts() {
        Post post = activePost();
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(reactionRepository.findByPostIdAndUserIdAndDeletedAtIsNull(postId, userId)).thenReturn(Optional.empty());
        when(reactionRepository.countByFamilyIdAndPostIdIn(familyId, List.of(postId)))
                .thenReturn(Collections.singletonList(new Object[]{postId, ReactionType.LIKE, 1L}));

        ReactionSummaryResponse summary = service.upsert(postId, new ReactionRequest(ReactionType.LIKE));

        assertThat(summary.postId()).isEqualTo(postId);
        assertThat(summary.total()).isEqualTo(1);
        assertThat(summary.myReaction()).isEqualTo(ReactionType.LIKE);
        assertThat(summary.reactionCounts())
                .containsEntry(ReactionType.LIKE, 1L)
                .containsEntry(ReactionType.LOVE, 0L)
                .containsEntry(ReactionType.HAHA, 0L)
                .containsEntry(ReactionType.SAD, 0L);
        verify(guard).requireMember(familyId);
        verify(reactionRepository).saveAndFlush(any(Reaction.class));
    }

    @Test
    void upsert_existingDifferentType_updatesWithoutCreatingDuplicate() {
        Post post = activePost();
        Reaction existing = new Reaction(familyId, postId, userId, ReactionType.LIKE);
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(reactionRepository.findByPostIdAndUserIdAndDeletedAtIsNull(postId, userId))
                .thenReturn(Optional.of(existing));
        when(reactionRepository.countByFamilyIdAndPostIdIn(familyId, List.of(postId)))
                .thenReturn(Collections.singletonList(new Object[]{postId, ReactionType.LOVE, 1L}));

        ReactionSummaryResponse summary = service.upsert(postId, new ReactionRequest(ReactionType.LOVE));

        assertThat(existing.getReactionType()).isEqualTo(ReactionType.LOVE);
        assertThat(summary.myReaction()).isEqualTo(ReactionType.LOVE);
        verify(reactionRepository).saveAndFlush(existing);
    }

    @Test
    void remove_existingReaction_softDeletes() {
        Post post = activePost();
        Reaction existing = new Reaction(familyId, postId, userId, ReactionType.HAHA);
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(reactionRepository.findByPostIdAndUserIdAndDeletedAtIsNull(postId, userId))
                .thenReturn(Optional.of(existing));

        service.remove(postId);

        assertThat(existing.isDeleted()).isTrue();
        verify(reactionRepository).saveAndFlush(existing);
    }

    @Test
    void upsert_otherFamily_throwsPerm001() {
        Post post = activePost();
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        doThrow(new ApiException(ErrorCode.PERM_001)).when(guard).requireMember(familyId);

        assertThatThrownBy(() -> service.upsert(postId, new ReactionRequest(ReactionType.LIKE)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
        verify(reactionRepository, never()).saveAndFlush(any());
    }

    @Test
    void upsert_hiddenPost_throwsNotFound001() {
        Post hiddenPost = activePost();
        ReflectionTestUtils.setField(hiddenPost, "hiddenAt", Instant.parse("2026-12-30T01:00:00Z"));
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(hiddenPost));

        assertThatThrownBy(() -> service.upsert(postId, new ReactionRequest(ReactionType.SAD)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }

    private Post activePost() {
        Post post = new Post(familyId, null, userId, PostType.NORMAL, PostAudience.FAMILY, "Nội dung");
        ReflectionTestUtils.setField(post, "id", postId);
        return post;
    }
}
