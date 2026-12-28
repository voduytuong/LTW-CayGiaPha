package com.giapha.common.audit;

import java.util.Map;
import java.util.UUID;

/**
 * Ghi nhật ký kiểm toán (FR-78). Chỉ thêm, không có hàm sửa hoặc xóa.
 *
 * <p>Gọi bên trong {@code @Transactional} của thao tác ghi: thao tác bị hoàn tác thì nhật ký cũng bị hoàn tác.
 * Gọi ngoài giao dịch sẽ báo lỗi ngay. Địa chỉ IP tự lấy từ yêu cầu đang xử lý.
 *
 * <p>Không đưa mật khẩu, token hoặc mã đặt lại mật khẩu vào {@code detail}.
 */
public interface AuditLogger {

    /**
     * Người thực hiện là người đang đăng nhập.
     *
     * @param targetType loại đối tượng, ví dụ USER, PERSON, POST
     * @param familyId   dòng họ liên quan, null khi hành động không thuộc dòng họ nào
     * @param detail     chi tiết thêm, có thể null
     */
    void log(AuditAction action, String targetType, UUID targetId, UUID familyId, Map<String, Object> detail);

    /** Nêu rõ người thực hiện khi chưa có ai đăng nhập: đăng ký, đăng nhập, việc chạy định kỳ. */
    void logAs(UUID actorUserId, String actorRole, AuditAction action, String targetType, UUID targetId,
               Map<String, Object> detail);
}
