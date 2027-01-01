package com.giapha.modules.auth.api;

import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserStatus;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Đọc thông tin tài khoản từ module khác. */
public interface UserQuery {

    /** Trạng thái tài khoản; ném NOT_FOUND_001 khi tài khoản không tồn tại hoặc đã xóa. */
    UserStatus getStatus(UUID userId);

    /** Vai trò hệ thống đang có; rỗng khi tài khoản không tồn tại. */
    Set<RoleName> getRoles(UUID userId);

    /**
     * Họ tên của nhiều tài khoản trong một truy vấn, ví dụ tác giả của một trang bài đăng.
     * Mã không tìm thấy thì không có trong kết quả.
     */
    Map<UUID, String> getFullNames(Collection<UUID> userIds);

    /**
     * Email, số điện thoại của nhiều tài khoản trong một truy vấn, kể cả tài khoản đang bị khóa.
     * Mã không tìm thấy hoặc đã xóa thì không có trong kết quả.
     *
     * <p>Hàm này không kiểm tra quyền. Chỉ chính chủ và người quản lý trong phạm vi được xem thông tin liên hệ
     * (NFR-25), nên nơi gọi chỉ truyền mã của những hồ sơ mà người đang đăng nhập được xem đầy đủ.
     */
    Map<UUID, UserContact> getContacts(Collection<UUID> userIds);

    /** {@code phone} là null khi tài khoản chưa khai số điện thoại. */
    record UserContact(String email, String phone) {
    }
}
