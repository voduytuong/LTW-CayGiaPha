package com.giapha.modules.auth.service;

import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.dto.MembershipResponse;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tình trạng thuộc dòng họ của tài khoản, kèm tên dòng họ và chi (FR-09, FR-10, FR-84).
 *
 * <p>Tách khỏi MembershipService vì cần hỏi tên dòng họ và chi, mà module genealogy lại phụ thuộc MembershipService.
 */
@Service
public class MyMembershipService {

    private final MemberVerificationRepository repository;
    private final FamilyQuery families;
    private final BranchQuery branches;

    public MyMembershipService(MemberVerificationRepository repository, FamilyQuery families, BranchQuery branches) {
        this.repository = repository;
        this.families = families;
        this.branches = branches;
    }

    /** Của người đang đăng nhập. Null khi chưa từng xin gia nhập, hoặc dòng họ của yêu cầu cũ đã bị xóa. */
    @Transactional(readOnly = true)
    public MembershipResponse get() {
        UUID userId = CurrentUser.require().userId();
        return findLatest(List.of(userId)).get(userId);
    }

    /** Của nhiều tài khoản, ba truy vấn cho cả trang. Ai không có thì không có trong kết quả. */
    @Transactional(readOnly = true)
    public Map<UUID, MembershipResponse> findLatest(Collection<UUID> userIds) {
        Map<UUID, MemberVerification> latest = repository.findLatestFirst(userIds).stream().collect(
                Collectors.toMap(MemberVerification::getUserId, m -> m, (first, older) -> first, LinkedHashMap::new));
        Map<UUID, String> familyNames = families.getNames(
                latest.values().stream().map(MemberVerification::getFamilyId).collect(Collectors.toSet()));
        Map<UUID, String> branchNames = branches.getNames(latest.values().stream()
                .map(MemberVerification::getBranchId).filter(Objects::nonNull).collect(Collectors.toSet()));
        latest.values().removeIf(m -> !familyNames.containsKey(m.getFamilyId()));
        return latest.values().stream().collect(Collectors.toMap(MemberVerification::getUserId,
                m -> toResponse(m, familyNames, branchNames)));
    }

    private static MembershipResponse toResponse(MemberVerification latest, Map<UUID, String> familyNames,
                                                 Map<UUID, String> branchNames) {
        UUID branchId = latest.getBranchId();
        boolean familyHead = latest.getRole() == MemberRole.BRANCH_ADMIN && branchId == null;
        return new MembershipResponse(latest.getStatus(), latest.getFamilyId(), familyNames.get(latest.getFamilyId()),
                branchId, branchId == null ? null : branchNames.get(branchId), latest.getRole().name(), familyHead,
                latest.getRejectReason(), latest.getId());
    }
}
