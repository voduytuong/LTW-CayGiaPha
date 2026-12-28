package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.MemberVerification;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MemberVerificationRepository extends JpaRepository<MemberVerification, UUID> {

    /** Mỗi tài khoản có nhiều nhất một bản ghi APPROVED còn hiệu lực (UNIQUE active_user_id). */
    @Query("select m from MemberVerification m "
            + "where m.userId = :userId and m.status = 'APPROVED' and m.deletedAt is null")
    Optional<MemberVerification> findApprovedByUserId(UUID userId);
}
