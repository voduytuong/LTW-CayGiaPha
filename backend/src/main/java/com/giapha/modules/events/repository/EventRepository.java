package com.giapha.modules.events.repository;

import com.giapha.modules.events.entity.Event;
import com.giapha.modules.events.entity.EventType;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, UUID> {

    Optional<Event> findByIdAndDeletedAtIsNull(UUID id);

    /**
     * Khóa dòng tới hết giao dịch rồi mới đọc, dùng trước khi sửa hoặc xóa. Hibernate ghi lại mọi cột,
     * nên bản đọc cũ sẽ làm sự kiện vừa bị xóa hiện trở lại.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id and e.deletedAt is null")
    Optional<Event> findActiveForUpdate(@Param("id") UUID id);

    @Query("""
            select e from Event e
            where e.familyId = :familyId and e.deletedAt is null and e.hiddenAt is null
              and (:type is null or e.eventType = :type)
            """)
    Page<Event> search(@Param("familyId") UUID familyId, @Param("type") EventType type,
                       Pageable pageable);
}
