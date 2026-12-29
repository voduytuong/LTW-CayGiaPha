package com.giapha.modules.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.audit.AuditAction;
import com.giapha.common.audit.AuditLogger;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.common.security.PermissionGuard;
import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.modules.auth.api.UserQuery;
import com.giapha.modules.community.dto.PostRequest;
import com.giapha.modules.community.dto.PostResponse;
import com.giapha.modules.community.entity.Media;
import com.giapha.modules.community.entity.Post;
import com.giapha.modules.community.entity.PostAudience;
import com.giapha.modules.community.entity.PostType;
import com.giapha.modules.community.entity.ReactionType;
import com.giapha.modules.community.repository.MediaRepository;
import com.giapha.modules.community.repository.PostRepository;
import com.giapha.modules.community.repository.ReactionRepository;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Kiểm thử đơn vị cho PostService: quyền đăng NEWS, gắn ảnh, phạm vi tuần 2 và nhật ký (FR-65). */
class PostServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-30T08:00:00Z");

    private final PostRepository postRepository = mock(PostRepository.class);
    private final MediaRepository mediaRepository = mock(MediaRepository.class);
    private final ReactionRepository reactionRepository = mock(ReactionRepository.class);
    private final MembershipQuery memberships = mock(MembershipQuery.class);
    private final UserQuery users = mock(UserQuery.class);
    private final FamilyQuery families = mock(FamilyQuery.class);
    private final PermissionGuard guard = mock(PermissionGuard.class);
    private final AuditLogger auditLogger = mock(AuditLogger.class);

    private final PostService postService = new PostService(
            postRepository, mediaRepository, reactionRepository,
            memberships, users, families, guard, auditLogger);

    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        loginAs(userId, "MEMBER");
        when(memberships.getMembership(userId)).thenReturn(new MembershipView(familyId, branchId, "MEMBER"));
        when(users.getFullNames(anyCollection())).thenReturn(Map.of(userId, "Nguyễn Thái Sơn"));
        when(mediaRepository.findByFamilyIdAndOwnerTypeAndOwnerIdInAndDeletedAtIsNullOrderByCreatedAtAsc(
                eq(familyId), eq("POST"), anyCollection())).thenReturn(List.of());
        when(reactionRepository.countByFamilyIdAndPostIdIn(eq(familyId), anyCollection())).thenReturn(List.of());
        when(reactionRepository.findByFamilyIdAndPostIdInAndUserIdAndDeletedAtIsNull(
                eq(familyId), anyCollection(), any())).thenReturn(List.of());
        when(postRepository.countVisibleCommentsByPostIds(eq(familyId.toString()), anyCollection()))
                .thenReturn(List.of());
        when(postRepository.saveAndFlush(any(Post.class))).thenAnswer(inv -> {
            Post post = inv.getArgument(0);
            if (post.getId() == null) {
                ReflectionTestUtils.setField(post, "id", UUID.randomUUID());
                ReflectionTestUtils.setField(post, "createdAt", NOW);
            }
            return post;
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_normalPostWithOwnImage_attachesMediaAndLogsAudit() {
        Media media = media(familyId, userId, "image/jpeg", null);
        when(mediaRepository.findActiveForUpdate(any())).thenReturn(List.of(media));

        PostResponse response = postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "  Họp họ đầu xuân  ",
                        List.of(media.getId())),
                null);

        assertThat(response.content()).isEqualTo("Họp họ đầu xuân");
        assertThat(response.authorName()).isEqualTo("Nguyễn Thái Sơn");
        assertThat(response.reactionCounts()).containsOnlyKeys(
                ReactionType.LIKE, ReactionType.LOVE, ReactionType.HAHA, ReactionType.SAD);
        assertThat(media.getOwnerType()).isEqualTo("POST");
        assertThat(media.getOwnerId()).isEqualTo(response.id());
        verify(auditLogger).log(eq(AuditAction.POST_CREATED), eq("POST"), eq(response.id()), eq(familyId), any());
    }

    @Test
    void create_newsAsPlainMember_throwsPerm001() {
        doThrow(new ApiException(ErrorCode.PERM_001)).when(guard).requireManager(familyId, branchId);

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NEWS, PostAudience.FAMILY, null, "Tin tức dòng họ", null), null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
    }

    @Test
    void create_newsAsBranchHead_passesOwnBranchToGuard() {
        when(memberships.getMembership(userId))
                .thenReturn(new MembershipView(familyId, branchId, "BRANCH_ADMIN"));

        PostResponse response = postService.create(
                new PostRequest(PostType.NEWS, PostAudience.FAMILY, null, "Thông báo chi 1", null), null);

        assertThat(response.postType()).isEqualTo(PostType.NEWS);
        verify(guard).requireManager(familyId, branchId);
    }

    @Test
    void create_branchOrDescendantsAudience_throwsValid001() {
        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.BRANCH, branchId, "Tin riêng chi", null), null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.VALID_001));

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.DESCENDANTS, null, "Tin con cháu", null), null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.VALID_001));
    }

    @Test
    void create_mediaOfAnotherUserOrFamily_throwsPerm001() {
        Media otherUsersMedia = media(familyId, UUID.randomUUID(), "image/png", null);
        when(mediaRepository.findActiveForUpdate(any())).thenReturn(List.of(otherUsersMedia));

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "Kèm ảnh người khác",
                        List.of(otherUsersMedia.getId())),
                null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));

        Media otherFamilyMedia = media(UUID.randomUUID(), userId, "image/png", null);
        when(mediaRepository.findActiveForUpdate(any())).thenReturn(List.of(otherFamilyMedia));

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "Kèm ảnh họ khác",
                        List.of(otherFamilyMedia.getId())),
                null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
    }

    @Test
    void create_pdfOrAlreadyAttachedMedia_throwsValid001() {
        Media pdfMedia = media(familyId, userId, "application/pdf", null);
        when(mediaRepository.findActiveForUpdate(any())).thenReturn(List.of(pdfMedia));

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "Kèm PDF",
                        List.of(pdfMedia.getId())),
                null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.VALID_001));

        Media usedMedia = media(familyId, userId, "image/jpeg", UUID.randomUUID());
        when(mediaRepository.findActiveForUpdate(any())).thenReturn(List.of(usedMedia));

        assertThatThrownBy(() -> postService.create(
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "Ảnh đã gắn",
                        List.of(usedMedia.getId())),
                null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.VALID_001));
    }

    @Test
    void update_notAuthor_throwsPerm001() {
        Post post = post(familyId, UUID.randomUUID(), PostType.NORMAL);
        when(postRepository.findActiveForUpdate(post.getId())).thenReturn(Optional.of(post));

        assertThatThrownBy(() -> postService.update(post.getId(),
                new PostRequest(PostType.NORMAL, PostAudience.FAMILY, null, "Sửa trộm", null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
    }

    @Test
    void delete_nonAuthorRequiresManagerPermission() {
        Post post = post(familyId, UUID.randomUUID(), PostType.NORMAL);
        when(postRepository.findActiveForUpdate(post.getId())).thenReturn(Optional.of(post));
        doThrow(new ApiException(ErrorCode.PERM_001)).when(guard).requireManager(familyId, null);

        assertThatThrownBy(() -> postService.delete(post.getId()))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
    }

    @Test
    void list_batchesAuthorNamesAndReactionsOncePerPage() {
        Post first = post(familyId, userId, PostType.NORMAL);
        Post second = post(familyId, UUID.randomUUID(), PostType.NEWS);
        PageRequest pageable = PageRequest.of(0, 20);
        when(postRepository.findVisiblePosts(familyId, null, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));

        Page<PostResponse> page = postService.list(null, null, null, null, 0, 20);

        assertThat(page.getTotalElements()).isEqualTo(2);
        verify(users, times(1)).getFullNames(anyCollection());
        verify(reactionRepository, times(1)).countByFamilyIdAndPostIdIn(eq(familyId), anyCollection());
        verify(mediaRepository, times(1))
                .findByFamilyIdAndOwnerTypeAndOwnerIdInAndDeletedAtIsNullOrderByCreatedAtAsc(
                        eq(familyId), eq("POST"), anyCollection());
    }

    private static Media media(UUID familyId, UUID uploaderId, String mimeType, UUID ownerId) {
        Media media = new Media(familyId, "POST", UUID.randomUUID() + ".jpg", "anh.jpg", mimeType, 1024);
        ReflectionTestUtils.setField(media, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(media, "createdBy", uploaderId);
        ReflectionTestUtils.setField(media, "createdAt", NOW);
        if (ownerId != null) {
            media.attachTo("POST", ownerId);
        }
        return media;
    }

    private static Post post(UUID familyId, UUID authorId, PostType postType) {
        Post post = new Post(familyId, null, authorId, postType, PostAudience.FAMILY, "Nội dung mẫu");
        ReflectionTestUtils.setField(post, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(post, "createdAt", NOW);
        return post;
    }

    private static void loginAs(UUID userId, String role) {
        AuthenticatedUser user = new AuthenticatedUser(userId, UUID.randomUUID(), Set.of(role));
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
}
