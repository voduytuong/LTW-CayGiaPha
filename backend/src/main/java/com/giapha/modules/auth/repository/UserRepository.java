package com.giapha.modules.auth.repository;

import com.giapha.modules.auth.entity.User;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** findActive...: tài khoản chưa xóa mềm, kể cả khi đang bị khóa. Điều kiện của trang quản trị ở {@link UserSearch}. */
public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    @Query("select u from User u where u.email = :email and u.deletedAt is null")
    Optional<User> findActiveByEmail(String email);

    @Query("select u from User u where u.id = :id and u.deletedAt is null")
    Optional<User> findActiveById(UUID id);

    /**
     * Đọc trạng thái mới nhất và giữ dòng tài khoản không bị khóa, đổi mật khẩu tới hết giao dịch. Giao dịch nào
     * vừa dùng tài khoản vừa dùng phiên thì lấy khóa tài khoản trước, nếu không hai bên chờ khóa của nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select u from User u where u.id = :id and u.deletedAt is null")
    Optional<User> holdActiveById(UUID id);

    /** Như trên nhưng không cho giao dịch nào khác giữ dòng này, dùng khi thao tác phải chạy lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id and u.deletedAt is null")
    Optional<User> findActiveByIdForUpdate(UUID id);

    /**
     * Ghi giờ đăng nhập và khóa dòng tài khoản tới hết giao dịch. Trả 0 khi tài khoản vừa bị khóa, xóa, hoặc mật khẩu
     * vừa đổi sau lúc so với {@code verifiedHash}.
     * Chỉ sửa đúng cột cần sửa: lưu cả User sẽ ghi lại mọi cột theo bản đã đọc, làm tài khoản vừa bị khóa mở lại.
     */
    @Modifying
    @Query("update User u set u.lastLoginAt = :now, u.updatedAt = :now where u.id = :id and u.deletedAt is null "
            + "and u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE and u.passwordHash = :verifiedHash")
    int recordLoginIfActive(UUID id, String verifiedHash, Instant now);

    /** Trạng thái mới nhất, kể cả khi giao dịch này đã đọc tài khoản từ trước. */
    @Query(value = "select status from users where id = :id and deleted_at is null for share", nativeQuery = true)
    Optional<String> readLatestStatus(String id);

    /**
     * Sửa hồ sơ của chính chủ. Giá trị null thì giữ cột đó; số điện thoại rỗng thì xóa. Trả 0 khi tài khoản vừa
     * bị khóa hoặc xóa.
     */
    @Modifying
    @Query("update User u set u.fullName = coalesce(:fullName, u.fullName), "
            + "u.searchName = coalesce(:searchName, u.searchName), "
            + "u.phone = nullif(coalesce(:phone, u.phone), ''), "
            + "u.dateOfBirth = coalesce(:dateOfBirth, u.dateOfBirth), u.updatedAt = :now, u.updatedBy = :id "
            + "where u.id = :id and u.deletedAt is null "
            + "and u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE")
    int updateProfileIfActive(UUID id, String fullName, String searchName, String phone, LocalDate dateOfBirth,
                              Instant now);

    /** Trả 0 khi tài khoản vừa bị khóa hoặc xóa. */
    @Modifying
    @Query("update User u set u.passwordHash = :passwordHash, u.updatedAt = :now, u.updatedBy = :id "
            + "where u.id = :id and u.deletedAt is null "
            + "and u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE")
    int changePasswordIfActive(UUID id, String passwordHash, Instant now);

    /** Trả 0 khi tài khoản không tồn tại hoặc đã bị khóa từ trước. */
    @Modifying
    @Query("update User u set u.status = com.giapha.modules.auth.entity.UserStatus.LOCKED, u.lockReason = :reason, "
            + "u.updatedAt = :now, u.updatedBy = :by where u.id = :id and u.deletedAt is null "
            + "and u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE")
    int lockIfActive(UUID id, String reason, UUID by, Instant now);

    /** Trả 0 khi tài khoản không tồn tại hoặc đang hoạt động. */
    @Modifying
    @Query("update User u set u.status = com.giapha.modules.auth.entity.UserStatus.ACTIVE, u.lockReason = null, "
            + "u.updatedAt = :now, u.updatedBy = :by where u.id = :id and u.deletedAt is null "
            + "and u.status = com.giapha.modules.auth.entity.UserStatus.LOCKED")
    int unlockIfLocked(UUID id, UUID by, Instant now);

    @Query("select u.id as id, u.fullName as fullName from User u where u.id in :ids and u.deletedAt is null")
    List<NameView> findNamesByIds(Collection<UUID> ids);

    @Query("select u.id as id, u.email as email, u.phone as phone from User u "
            + "where u.id in :ids and u.deletedAt is null")
    List<ContactView> findContactsByIds(Collection<UUID> ids);

    /** Không nạp User, để sau đó giữ dòng tài khoản vẫn đọc được trạng thái mới nhất. */
    @Query("select u.id as id, u.email as email, u.phone as phone from User u "
            + "where u.email = :email and u.deletedAt is null")
    Optional<ContactView> findContactByEmail(String email);

    interface NameView {

        UUID getId();

        String getFullName();
    }

    interface ContactView {

        UUID getId();

        String getEmail();

        String getPhone();
    }
}
