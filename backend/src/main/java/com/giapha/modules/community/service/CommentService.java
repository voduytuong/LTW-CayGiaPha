package com.giapha.modules.community.service;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.CurrentUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.dto.CommentRequest;
import com.giapha.modules.community.dto.CommentResponse;
import com.giapha.modules.community.entity.Comment;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.repository.CommentRepository;
import com.giapha.modules.community.repository.PostRepository;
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
 * Nghiệp vụ bình luận và trả lời bình luận một cấp (FR-67, FR-77, SRS-30).
 * Gửi thông báo qua {@link NotificationCommand} trong cùng giao dịch nghiệp vụ.
 */
@Service
public class CommentService {

    private static final String FALLBACK_AUTHOR_NAME = "Thành viên";
    private static final int PREVIEW_MAX_LENGTH = 120;

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserQuery userQuery;
    private final PermissionGuard guard;
    private final NotificationCommand notificationCommand;
    private final AuditLogger auditLogger;

    public CommentService(CommentRepository commentRepository, PostRepository postRepository,
                          UserQuery userQuery, PermissionGuard guard,
                          NotificationCommand notificationCommand, AuditLogger auditLogger) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.userQuery = userQuery;
        this.guard = guard;
        this.notificationCommand = notificationCommand;
        this.auditLogger = auditLogger;
    }

    /** Danh sách bình luận hiển thị của bài viết, xếp theo thời gian tăng dần; nạp tên tác giả theo lô. */
    @Transactional(readOnly = true)
    public Page<CommentResponse> list(UUID postId, int page, int size) {
        Post post = findVisiblePost(postId);
        Page<Comment> comments = commentRepository
                .findByFamilyIdAndPostIdAndHiddenAtIsNullAndDeletedAtIsNullOrderByCreatedAtAsc(
                        post.getFamilyId(), post.getId(), PageRequest.of(page, size));
        if (comments.isEmpty()) {
            return comments.map(c -> CommentResponse.from(c, FALLBACK_AUTHOR_NAME));
        }

        Set<UUID> authorIds = new LinkedHashSet<>();
        for (Comment comment : comments.getContent()) {
            authorIds.add(comment.getAuthorId());
        }
        Map<UUID, String> names = userQuery.getFullNames(authorIds);
        return comments.map(c -> CommentResponse.from(c, names.getOrDefault(c.getAuthorId(), FALLBACK_AUTHOR_NAME)));
    }

    /** Thêm bình luận mới hoặc trả lời bình luận (chỉ một cấp – SRS-30) và thông báo cho người liên quan. */
    @Transactional
    public CommentResponse create(UUID postId, CommentRequest request) {
        UUID callerId = CurrentUser.require().userId();
        Post post = lockVisiblePost(postId);

        Comment parent = null;
        if (request.parentCommentId() != null) {
            parent = commentRepository.findByIdAndDeletedAtIsNull(request.parentCommentId())
                    .orElseThrow(() -> ApiException.invalidField("parentCommentId", "Bình luận gốc không tồn tại"));
            if (!parent.getPostId().equals(post.getId()) || !parent.getFamilyId().equals(post.getFamilyId())
                    || parent.isHidden()) {
                throw ApiException.invalidField("parentCommentId", "Bình luận gốc không thuộc bài viết này");
            }
            if (parent.getParentCommentId() != null) {
                throw ApiException.invalidField("parentCommentId", "Chỉ hỗ trợ trả lời bình luận một cấp");
            }
        }

        String normalizedContent = request.content().trim();
        Comment saved = commentRepository.saveAndFlush(new Comment(
                post.getFamilyId(), post.getId(), callerId,
                parent != null ? parent.getId() : null, normalizedContent));

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("postId", post.getId().toString());
        if (parent != null) {
            auditDetail.put("parentCommentId", parent.getId().toString());
        }
        auditLogger.log(AuditAction.COMMENT_CREATED, "COMMENT", saved.getId(), post.getFamilyId(), auditDetail);

        String actorName = userQuery.getFullNames(List.of(callerId)).getOrDefault(callerId, FALLBACK_AUTHOR_NAME);
        sendCommentNotifications(post, parent, saved, callerId, actorName, normalizedContent);
        return CommentResponse.from(saved, actorName);
    }

    /** Xóa mềm bình luận (tác giả, Trưởng chi trong phạm vi, Trưởng họ hoặc Quản trị viên – FR-77). */
    @Transactional
    public void delete(UUID commentId) {
        AuthenticatedUser caller = CurrentUser.require();
        Comment comment = commentRepository.findByIdAndDeletedAtIsNull(commentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        guard.requireMember(comment.getFamilyId());

        if (!comment.getAuthorId().equals(caller.userId())) {
            Post post = postRepository.findByIdAndDeletedAtIsNull(comment.getPostId()).orElse(null);
            UUID scopeBranchId = post != null ? post.getBranchId() : null;
            guard.requireManager(comment.getFamilyId(), scopeBranchId);
        }

        // Nếu xóa bình luận gốc thì xóa mềm luôn các trả lời con để tránh bản ghi mồ côi.
        if (comment.getParentCommentId() == null) {
            List<Comment> replies = commentRepository.findByParentCommentIdAndDeletedAtIsNull(comment.getId());
            for (Comment reply : replies) {
                reply.softDelete();
            }
            if (!replies.isEmpty()) {
                commentRepository.saveAllAndFlush(replies);
            }
        }

        comment.softDelete();
        commentRepository.saveAndFlush(comment);
        auditLogger.log(AuditAction.COMMENT_DELETED, "COMMENT", comment.getId(), comment.getFamilyId(),
                Map.of("postId", comment.getPostId().toString()));
    }

    private void sendCommentNotifications(Post post, Comment parent, Comment saved,
                                          UUID callerId, String actorName, String content) {
        String preview = content.length() <= PREVIEW_MAX_LENGTH
                ? content
                : content.substring(0, PREVIEW_MAX_LENGTH) + "…";
        Map<String, Object> payload = Map.of(
                "postId", post.getId().toString(),
                "commentId", saved.getId().toString());

        UUID parentAuthorId = parent != null ? parent.getAuthorId() : null;
        if (parentAuthorId != null && !parentAuthorId.equals(callerId)) {
            notificationCommand.create(
                    post.getFamilyId(),
                    parentAuthorId,
                    NotificationType.COMMENT_REPLIED,
                    actorName + " đã trả lời bình luận của bạn",
                    preview,
                    payload);
        }

        UUID postAuthorId = post.getAuthorId();
        if (!postAuthorId.equals(callerId) && !postAuthorId.equals(parentAuthorId)) {
            notificationCommand.create(
                    post.getFamilyId(),
                    postAuthorId,
                    NotificationType.POST_COMMENTED,
                    actorName + " đã bình luận bài viết của bạn",
                    preview,
                    payload);
        }
    }

    private Post findVisiblePost(UUID postId) {
        Post post = postRepository.findByIdAndDeletedAtIsNull(postId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
        guard.requireMember(post.getFamilyId());
        if (post.isHidden()) {
            throw new ApiException(ErrorCode.NOT_FOUND_001);
        }
        return post;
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
}
