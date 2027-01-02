package com.giapha.modules.genealogy.api;

import java.time.LocalDate;
import java.util.UUID;

/**
 * SRS-33. Gọi trong ngữ cảnh người đăng nhập, dùng chung kiểm quyền và giao dịch với API thành viên.
 *
 * <p>Nơi gọi đã mở giao dịch riêng thì mức READ_COMMITTED khai báo ở đây không có tác dụng: giao dịch bên ngoài cũng
 * phải đặt {@code @Transactional(isolation = Isolation.READ_COMMITTED)}, nếu không có thể đọc phải chi vừa bị xóa.
 */
public interface PersonCommand {
    UUID createPerson(UUID familyId, Profile profile, boolean deceased);

    /** Thay thông tin thông thường, không thay tình trạng mất hay tài khoản. */
    void updatePerson(UUID familyId, UUID personId, Profile profile);

    void linkAccount(UUID familyId, UUID personId, UUID userId, String reason);

    void unlinkAccount(UUID familyId, UUID personId, UUID userId);

    /** Dùng ngày dương đã quy đổi hoặc năm sinh. branchId null là chủ động không gán chi. */
    record Profile(String fullName, String gender, LocalDate birthDate, Integer birthYear,
                   String birthplace, String currentProvince, String currentAddress,
                   UUID branchId, UUID avatarMediaId, String note) {}
}
