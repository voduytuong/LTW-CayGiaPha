package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Thu hồi nếu chưa thu hồi. Trả 0 khi phiên đã bị thu hồi trước đó: hai yêu cầu dùng cùng một token
     * thì MySQL cho đúng một câu lệnh sửa được dòng này.
     */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now, t.updatedAt = :now "
            + "where t.id = :id and t.revokedAt is null")
    int revokeIfActive(UUID id, Instant now);

    /** Thu hồi mọi phiên còn hiệu lực của một tài khoản. */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now, t.updatedAt = :now "
            + "where t.userId = :userId and t.revokedAt is null")
    int revokeAllOfUser(UUID userId, Instant now);
}
