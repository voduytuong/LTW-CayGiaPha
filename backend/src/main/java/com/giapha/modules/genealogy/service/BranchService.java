package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.entity.Branch;
import com.giapha.modules.genealogy.repository.BranchRepository;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Chi họ (FR-18). Module khác đọc qua {@link BranchQuery}. */
@Service
public class BranchService implements BranchQuery {

    private final BranchRepository branchRepository;

    public BranchService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public BranchView getBranch(UUID branchId) {
        Branch b = find(branchId);
        return new BranchView(b.getId(), b.getFamilyId(), b.getName(), b.getParentBranchId(),
                b.getOriginPersonId(), b.getHeadPersonId());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> getSubtreeIds(UUID branchId) {
        List<Branch> all = branchRepository.findByFamilyIdAndDeletedAtIsNull(find(branchId).getFamilyId());
        Set<UUID> result = new LinkedHashSet<>();
        Deque<UUID> queue = new ArrayDeque<>();
        queue.add(branchId);
        while (!queue.isEmpty()) {
            UUID current = queue.remove();
            // Bỏ qua mã đã gặp để dữ liệu lỗi tạo vòng không làm lặp vô hạn.
            if (result.add(current)) {
                all.stream()
                        .filter(b -> current.equals(b.getParentBranchId()))
                        .forEach(b -> queue.add(b.getId()));
            }
        }
        return result;
    }

    private Branch find(UUID branchId) {
        return branchRepository.findByIdAndDeletedAtIsNull(branchId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND_001));
    }
}
