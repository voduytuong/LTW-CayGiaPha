package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.AuditLog;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Kế thừa Repository chứ không phải JpaRepository, để không có sẵn hàm sửa hoặc xóa nhật ký (FR-78).
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID> {

    AuditLog save(AuditLog entry);
}
