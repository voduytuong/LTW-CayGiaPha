package com.giapha.modules.genealogy.api;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Dùng trong cây gia phả. Kiểm tra quyền theo họ của người đang đăng nhập, bỏ hồ sơ đã xóa. */
public interface PersonQuery {
    PersonView getPerson(UUID personId);

    List<PersonView> listByFamily(UUID familyId);

    List<PersonMatch> findMatches(UUID familyId, UUID branchId, String fullName, LocalDate birthDate);

    Set<UUID> descendantsOf(UUID personId);

    /** Mã nội bộ để nối nút cây. Không trả trực tiếp bản ghi này từ Controller. */
    record PersonView(UUID id, UUID familyId, UUID branchId, String fullName, String gender,
                      Integer birthYear, Integer deathYear, Boolean isDeceased, UUID avatarMediaId) {}

    record PersonMatch(UUID id, String fullName, LocalDate birthDate, Integer birthYear, UUID branchId) {}
}
