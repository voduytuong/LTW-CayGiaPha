package com.giapha.modules.auth.api;

import com.giapha.modules.auth.entity.UserStatus;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Đọc thông tin tài khoản từ module khác. */
public interface UserQuery {

    /** Trạng thái tài khoản; ném NOT_FOUND_001 khi tài khoản không tồn tại hoặc đã xóa. */
    UserStatus getStatus(UUID userId);

    /**
     * Họ tên của nhiều tài khoản trong một truy vấn, ví dụ tác giả của một trang bài đăng.
     * Mã không tìm thấy thì không có trong kết quả.
     */
    Map<UUID, String> getFullNames(Collection<UUID> userIds);
}
