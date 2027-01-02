package com.giapha.modules.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.dto.CommentRequest;
import com.giapha.modules.community.dto.CommentResponse;
import com.giapha.modules.community.entity.Comment;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.repository.CommentRepository;
import com.giapha.modules.community.repository.PostRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Kiểm thử đơn vị cho CommentService: trả lời 1 cấp (SRS-30) và thông báo không tự gửi/không trùng (FR-67). */
class CommentServiceTest {

    private final CommentRepository commentRepository = mock(CommentRepository.class);
    private final PostRepository postRepository = mock(PostRepository.class);
    private final UserQuery userQuery = mock(UserQuery.class);
    private final PermissionGuard guard = mock(PermissionGuard.class);
    private final NotificationCommand notificationCommand = mock(NotificationCommand.class);
    private final AuditLogger auditLogger = mock(AuditLogger.class);

    private final CommentService service = new CommentService(
            commentRepository, postRepository, userQuery, guard, notificationCommand, auditLogger);

    private final UUID familyId = UUID.randomUUID();
    private final UUID postId = UUID.randomUUID();
    private final UUID postAuthorId = UUID.randomUUID();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_secondLevelReplyRejectedWithValid001() {
        UUID callerId = UUID.randomUUID();
        loginAs(callerId);
        Post post = samplePost();
        UUID rootId = UUID.randomUUID();
        UUID replyId = UUID.randomUUID();
        Comment level1Reply = sampleComment(replyId, postAuthorId, rootId);

        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(commentRepository.findByIdAndDeletedAtIsNull(replyId)).thenReturn(Optional.of(level1Reply));

        assertThatThrownBy(() -> service.create(postId, new CommentRequest(replyId, "Trả lời cấp 2")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getCode())
                .isEqualTo(ErrorCode.VALID_001);
        verify(commentRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_replyNotifiesParentAndPostAuthorWithoutSelfOrDuplicate() {
        UUID parentAuthorId = UUID.randomUUID();
        UUID replierId = UUID.randomUUID();
        loginAs(replierId);

        Post post = samplePost();
        UUID rootId = UUID.randomUUID();
        Comment rootComment = sampleComment(rootId, parentAuthorId, null);

        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(commentRepository.findByIdAndDeletedAtIsNull(rootId)).thenReturn(Optional.of(rootComment));
        when(commentRepository.saveAndFlush(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
        when(userQuery.getFullNames(anyCollection())).thenReturn(Map.of(replierId, "Nguyễn Văn C"));

        CommentResponse res = service.create(postId, new CommentRequest(rootId, "Cảm ơn bác nhiều"));

        assertThat(res.parentCommentId()).isEqualTo(rootId);
        assertThat(res.authorName()).isEqualTo("Nguyễn Văn C");
        verify(notificationCommand).create(
                eq(familyId), eq(parentAuthorId), eq(NotificationType.COMMENT_REPLIED), any(), any(), any());
        verify(notificationCommand).create(
                eq(familyId), eq(postAuthorId), eq(NotificationType.POST_COMMENTED), any(), any(), any());
    }

    @Test
    void create_selfCommentDoesNotNotifySelf() {
        loginAs(postAuthorId);
        Post post = samplePost();
        when(postRepository.findActiveForUpdate(postId)).thenReturn(Optional.of(post));
        when(commentRepository.saveAndFlush(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
            return c;
        });
        when(userQuery.getFullNames(anyCollection())).thenReturn(Map.of(postAuthorId, "Tác giả"));

        service.create(postId, new CommentRequest(null, "Tự bổ sung thêm thông tin"));

        verify(notificationCommand, never()).create(any(), any(), any(), any(), any(), any());
    }

    private void loginAs(UUID userId) {
        AuthenticatedUser caller = new AuthenticatedUser(userId, UUID.randomUUID(), Set.of("MEMBER"));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(caller, null, List.of()));
    }

    private Post samplePost() {
        Post post = new Post(familyId, null, postAuthorId, PostType.NORMAL, PostAudience.FAMILY, "Nội dung bài");
        ReflectionTestUtils.setField(post, "id", postId);
        return post;
    }

    private Comment sampleComment(UUID id, UUID authorId, UUID parentId) {
        Comment comment = new Comment(familyId, postId, authorId, parentId, "Nội dung");
        ReflectionTestUtils.setField(comment, "id", id);
        return comment;
    }
}
