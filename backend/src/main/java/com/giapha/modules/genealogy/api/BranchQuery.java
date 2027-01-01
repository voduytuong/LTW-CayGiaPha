package com.giapha.modules.genealogy.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Đọc chi họ từ module khác. */
public interface BranchQuery {

    /** Ném NOT_FOUND_001 khi chi không tồn tại hoặc đã xóa. */
    BranchView getBranch(UUID branchId);

    /** Mã của chi này và mọi chi con, cháu của nó. */
    Set<UUID> getSubtreeIds(UUID branchId);

    /** Như trên nhưng không ném lỗi, dùng khi chưa biết mã thuộc loại nào. */
    Optional<BranchView> findBranch(UUID id);

    /** Tên của nhiều chi trong một truy vấn. Chi không tồn tại hoặc đã xóa thì không có trong kết quả. */
    Map<UUID, String> getNames(Collection<UUID> branchIds);

    record BranchView(UUID id, UUID familyId, String name, UUID parentBranchId,
                      UUID originPersonId, UUID headPersonId) {
    }
}
