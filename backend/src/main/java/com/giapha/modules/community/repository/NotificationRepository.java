package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Notification;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn thông báo cá nhân; luôn lọc bản ghi chưa xóa mềm. */
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByIdAndDeletedAtIsNull(UUID id);

    Optional<Notification> findByIdAndRecipientUserIdAndDeletedAtIsNull(UUID id, UUID recipientUserId);

    Page<Notification> findByRecipientUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID recipientUserId, Pageable pageable);

    Page<Notification> findByRecipientUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID recipientUserId, Pageable pageable);

    long countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(UUID recipientUserId);

    /**
     * Lấy các thông báo phát sinh sau mốc {@code lastEventId} theo thứ tự {@code created_at} tăng dần
     * (không xếp theo UUID ngẫu nhiên – SRS-31) để gửi bù qua luồng SSE.
     */
    @Query("""
            select n from Notification n
            where n.recipientUserId = :recipientId
              and n.deletedAt is null
              and (n.createdAt > :afterCreatedAt
                   or (n.createdAt = :afterCreatedAt and n.id > :afterId))
            order by n.createdAt asc, n.id asc
            """)
    List<Notification> findMissedAfter(
            @Param("recipientId") UUID recipientId,
            @Param("afterCreatedAt") Instant afterCreatedAt,
            @Param("afterId") UUID afterId,
            Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Notification n
            set n.read = true, n.readAt = :now, n.updatedAt = :now, n.updatedBy = :recipientId
            where n.recipientUserId = :recipientId
              and n.read = false
              and n.deletedAt is null
            """)
    int markAllRead(@Param("recipientId") UUID recipientId, @Param("now") Instant now);
}
