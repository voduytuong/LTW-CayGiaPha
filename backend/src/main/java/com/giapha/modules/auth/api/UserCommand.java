package com.giapha.modules.auth.api;

import java.util.UUID;

/**
 * Khóa, mở khóa tài khoản từ module khác: thay tài khoản của hồ sơ (FR-13), ghi nhận đã mất (FR-29, FR-30).
 *
 * <p>Gọi ngay trong {@code @Transactional} của thao tác chính: thao tác chính lỗi thì tài khoản không bị khóa,
 * nhật ký cũng không ghi. Hai hàm không kiểm tra quyền, nơi gọi phải kiểm tra trước.
 */
public interface UserCommand {

    /**
     * Khóa tài khoản và kết thúc mọi phiên đăng nhập; người đó bị chặn ngay ở yêu cầu kế tiếp. Tự ghi USER_LOCKED.
     *
     * @param reason lý do hiện cho Quản trị viên khi mở khóa, ví dụ "Đã mất"; không rỗng, tối đa 255 ký tự
     * @return false khi tài khoản đã bị khóa từ trước: giữ nguyên lý do cũ, không coi là lỗi
     * @throws com.giapha.common.exception.ApiException NOT_FOUND_001 khi không có tài khoản này
     */
    boolean lock(UUID userId, String reason);

    /**
     * Mở khóa và xóa lý do khóa. Tự ghi USER_UNLOCKED. Người dùng phải đăng nhập lại.
     *
     * @return false khi tài khoản đang hoạt động
     * @throws com.giapha.common.exception.ApiException NOT_FOUND_001 khi không có tài khoản này
     */
    boolean unlock(UUID userId);
}
