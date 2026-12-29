package com.giapha.modules.community.repository;

import com.giapha.modules.community.entity.Notification;
import java.time.Instant;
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

    Page<Notification> findByRecipientUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID recipientUserId, Pageable pageable);

    Page<Notification> findByRecipientUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID recipientUserId, Pageable pageable);

    long countByRecipientUserIdAndReadFalseAndDeletedAtIsNull(UUID recipientUserId);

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
