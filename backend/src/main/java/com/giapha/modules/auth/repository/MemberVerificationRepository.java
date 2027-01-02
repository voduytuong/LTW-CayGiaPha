package com.giapha.modules.auth.repository;

import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import com.giapha.modules.auth.entity.MemberVerification;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MemberVerificationRepository extends JpaRepository<MemberVerification, UUID> {

    /** Mỗi tài khoản có nhiều nhất một bản ghi APPROVED còn hiệu lực (UNIQUE active_user_id). */
    @Query("select m from MemberVerification m "
            + "where m.userId = :userId and m.status = 'APPROVED' and m.deletedAt is null")
    Optional<MemberVerification> findApprovedByUserId(UUID userId);

    /**
     * Của mỗi người, bản ghi đứng trước là bản ghi cần lấy: yêu cầu đang chờ hoặc đã duyệt, không có thì yêu cầu gần
     * nhất đã kết thúc.
     */
    @Query("select m from MemberVerification m where m.userId in :userIds and m.deletedAt is null "
            + "order by case when m.status in ('PENDING', 'APPROVED') then 0 else 1 end, m.createdAt desc")
    List<MemberVerification> findLatestFirst(Collection<UUID> userIds);

    /** Yêu cầu đang chờ hoặc tư cách đang có, nhiều nhất một bản ghi; giữ dòng đó tới hết giao dịch. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MemberVerification m "
            + "where m.userId = :userId and m.status in ('PENDING', 'APPROVED') and m.deletedAt is null")
    Optional<MemberVerification> findActiveForUpdate(UUID userId);

    /** Trưởng họ hiện tại. Nơi gọi phải giữ dòng họ trước, để không ai bổ nhiệm thêm trong lúc này. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MemberVerification m where m.familyId = :familyId and m.branchId is null "
            + "and m.role = com.giapha.modules.auth.entity.MemberRole.BRANCH_ADMIN "
            + "and m.status = 'APPROVED' and m.deletedAt is null")
    List<MemberVerification> findFamilyHeadsForUpdate(UUID familyId);

    @Query("select count(m) > 0 from MemberVerification m "
            + "where m.userId = :userId and m.status in ('PENDING', 'APPROVED') and m.deletedAt is null")
    boolean existsActiveByUserId(UUID userId);

    @Query("select count(m) > 0 from MemberVerification m "
            + "where m.familyId = :familyId and m.status in ('PENDING', 'APPROVED') and m.deletedAt is null")
    boolean existsActiveByFamilyId(UUID familyId);

    @Query("select count(m) > 0 from MemberVerification m "
            + "where m.branchId = :branchId and m.status in ('PENDING', 'APPROVED') and m.deletedAt is null")
    boolean existsActiveByBranchId(UUID branchId);

    /** Chỉ hủy được khi còn PENDING, nên không đè lên kết quả người duyệt vừa ghi. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update MemberVerification m set m.status = 'CANCELLED', m.updatedAt = :now "
            + "where m.id = :id and m.status = 'PENDING' and m.deletedAt is null")
    int cancelPending(UUID id, Instant now);

    @Query("select m from MemberVerification m where m.familyId = :familyId and m.status = :status "
            + "and m.deletedAt is null order by m.createdAt")
    Page<MemberVerification> findRequests(UUID familyId, String status, Pageable pageable);

    @Query("select m from MemberVerification m where m.familyId = :familyId and m.status = :status "
            + "and m.branchId in :branchIds and m.deletedAt is null order by m.createdAt")
    Page<MemberVerification> findBranchRequests(UUID familyId, String status, Collection<UUID> branchIds,
                                                Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MemberVerification m where m.id = :id and m.deletedAt is null")
    Optional<MemberVerification> lockById(UUID id);

    /** Chỉ lấy mã, không nạp thực thể, để lần đọc sau khi khóa thấy dữ liệu mới. */
    @Query("select m.userId from MemberVerification m where m.id = :id and m.deletedAt is null")
    Optional<UUID> findUserIdOf(UUID id);

    @Query("select m.familyId from MemberVerification m where m.id = :id and m.deletedAt is null")
    Optional<UUID> findFamilyIdOf(UUID id);

    /** Người nhận thông báo: Trưởng họ và Trưởng chi của dòng họ. */
    @Query("select m from MemberVerification m where m.familyId = :familyId and m.status = 'APPROVED' "
            + "and m.role = com.giapha.modules.auth.entity.MemberRole.BRANCH_ADMIN and m.deletedAt is null")
    List<MemberVerification> findManagers(UUID familyId);
}
