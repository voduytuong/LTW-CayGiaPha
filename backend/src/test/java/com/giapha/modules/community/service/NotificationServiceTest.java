package com.giapha.modules.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.AuthenticatedUser;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.entity.Notification;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Kiểm thử đơn vị cho NotificationService và NotificationCommand (FR-71, FR-72). */
class NotificationServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-29T10:15:30.456Z");
    private static final Instant TRUNCATED_NOW = Instant.parse("2026-12-29T10:15:30Z");

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final NotificationService service = new NotificationService(repository, clock, eventPublisher);

    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();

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
    void list_unreadOnlyUsesUnreadRepositoryMethod() {
        Notification unread = sampleNotification(userId);
        PageRequest pageable = PageRequest.of(0, 20);
        when(repository.findByRecipientUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(userId, pageable))
                .thenReturn(new PageImpl<>(List.of(unread), pageable, 1));

        Page<NotificationResponse> result = service.list(true, 0, 20);

        assertThat(result.getTotalElements()).isEqualTo(1);
        NotificationResponse dto = result.getContent().get(0);
        assertThat(dto.notificationType()).isEqualTo(NotificationType.POST_COMMENTED);
        assertThat(dto.isRead()).isFalse();
        assertThat(dto.payload()).containsEntry("postId", "p-1");
    }

    @Test
    void markRead_ownUnreadNotification_marksReadAndSaves() {
        Notification notification = sampleNotification(userId);
        when(repository.findByIdAndDeletedAtIsNull(notification.getId())).thenReturn(Optional.of(notification));

        service.markRead(notification.getId());

        assertThat(notification.isRead()).isTrue();
        assertThat(notification.getReadAt()).isEqualTo(TRUNCATED_NOW);
        verify(repository).saveAndFlush(notification);
    }

    @Test
    void markRead_otherUsersNotification_throwsPerm001() {
        Notification otherUsers = sampleNotification(UUID.randomUUID());
        when(repository.findByIdAndDeletedAtIsNull(otherUsers.getId())).thenReturn(Optional.of(otherUsers));

        assertThatThrownBy(() -> service.markRead(otherUsers.getId()))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void markRead_missingId_throwsNotFound001() {
        UUID missingId = UUID.randomUUID();
        when(repository.findByIdAndDeletedAtIsNull(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(missingId))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
    }

    @Test
    void markAllRead_delegatesWithTruncatedClockTimestamp() {
        service.markAllRead();

        verify(repository).markAllRead(eq(userId), eq(TRUNCATED_NOW));
    }

    @Test
    @SuppressWarnings("unchecked")
    void createBulk_deduplicatesAndIgnoresNullRecipients() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();

        service.createBulk(
                familyId,
                Arrays.asList(u1, null, u2, u1),
                NotificationType.ANNOUNCEMENT_PUBLISHED,
                "Thông báo họp họ",
                "Mời bà con tham dự",
                Map.of("announcementId", "an-1"));

        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAllAndFlush(captor.capture());
        assertThat(captor.getValue())
                .extracting(Notification::getRecipientUserId)
                .containsExactly(u1, u2);
    }

    private Notification sampleNotification(UUID recipientId) {
        Notification n = new Notification(
                familyId,
                recipientId,
                NotificationType.POST_COMMENTED,
                "Bình luận mới",
                "Có người bình luận bài viết của bạn.",
                Map.of("postId", "p-1"));
        ReflectionTestUtils.setField(n, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(n, "createdAt", TRUNCATED_NOW);
        return n;
    }
}
