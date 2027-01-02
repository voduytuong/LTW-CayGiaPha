package com.giapha.modules.genealogy.api;

import java.util.Optional;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Đọc dòng họ từ module khác. */
public interface FamilyQuery {

    /** Ném NOT_FOUND_001 khi dòng họ không tồn tại hoặc đã xóa. */
    FamilyView getFamily(UUID familyId);

    /** Như trên nhưng không ném lỗi, dùng khi chưa biết mã thuộc loại nào. */
    Optional<FamilyView> findFamily(UUID id);
    /**
     * Như getFamily và giữ dòng họ tới hết giao dịch đang mở. Gọi trước khi đổi Trưởng họ hoặc gán tài khoản vào chi,
     * để không chạy xen với thao tác thêm, sửa, xóa chi.
     */
    FamilyView lockFamily(UUID familyId);

    /** Tên của nhiều dòng họ trong một truy vấn. Dòng họ không tồn tại hoặc đã xóa thì không có trong kết quả. */
    Map<UUID, String> getNames(Collection<UUID> familyIds);

    record FamilyView(UUID id, String name, String description) {
    }
}
