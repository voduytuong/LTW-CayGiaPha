package com.giapha.modules.auth.api;

import com.giapha.modules.auth.entity.MemberRole;
import java.util.UUID;

/** Thay đổi tư cách thành viên từ module khác. */
public interface MembershipCommand {

    /** Ghi người tạo dòng họ là Trưởng họ: BRANCH_ADMIN, đã duyệt, không gán chi (FR-16). */
    void addFamilyHead(UUID userId, UUID familyId);

    /**
     * Gán tài khoản vào dòng họ, hoặc đổi chi, vai trò trong dòng họ đang thuộc (FR-12, FR-14, FR-84). Có hiệu lực ngay
     * ở yêu cầu kế tiếp. Không kiểm tra quyền, nơi gọi phải kiểm tra trước. Tự ghi nhật ký.
     *
     * <p>Đang thuộc hoặc đang chờ vào dòng họ khác thì tư cách cũ kết thúc. Vai trò BRANCH_ADMIN mà không có chi là
     * bổ nhiệm Trưởng họ: người cũ về MEMBER trong cùng giao dịch (SRS-17).
     *
     * <p>Nơi gọi đã mở giao dịch riêng thì giao dịch đó phải đặt
     * {@code @Transactional(isolation = Isolation.READ_COMMITTED)}.
     *
     * @param branchId chi của người đó, null khi không gán chi
     * @throws com.giapha.common.exception.ApiException NOT_FOUND_001 khi không có tài khoản hoặc dòng họ; VALID_001 ở
     *         branchId khi chi không thuộc dòng họ; CONFLICT_001 khi tài khoản là Quản trị viên hệ thống (SRS-18)
     */
    void assign(UUID userId, UUID familyId, UUID branchId, MemberRole role);
}
