package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.PasswordResetCode;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, UUID> {

    /** Mã chưa dùng, chưa hủy, kể cả đã hết hạn. Nơi gọi phải giữ dòng tài khoản trước. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PasswordResetCode c "
            + "where c.userId = :userId and c.usedAt is null and c.deletedAt is null")
    List<PasswordResetCode> findUnusedForUpdate(UUID userId);
}
