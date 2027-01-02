package com.giapha.modules.genealogy.api;

import java.util.List;
import java.util.UUID;

/** Dùng trong cây gia phả. Kiểm tra quyền theo họ của người đang đăng nhập, bỏ hồ sơ đã xóa. */
public interface PersonQuery {
    ProfileTarget getProfileTarget(UUID personId);

    ProfileTarget lockProfileTarget(UUID personId);

    PersonView getPerson(UUID personId);

    List<PersonView> listByFamily(UUID familyId);

    /** Mã nội bộ để nối nút cây. Không trả trực tiếp bản ghi này từ Controller. */
    record ProfileTarget(UUID personId, UUID familyId, UUID branchId, boolean visible, boolean editable) {}

    record PersonView(UUID id, UUID familyId, UUID branchId, String fullName, String gender,
                      Integer birthYear, Integer deathYear, Boolean isDeceased, UUID avatarMediaId) {}
}
