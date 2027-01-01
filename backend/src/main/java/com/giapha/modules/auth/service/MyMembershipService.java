package com.giapha.modules.auth.service;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.common.security.CurrentUser;
import com.giapha.modules.auth.dto.MembershipResponse;
import com.giapha.modules.auth.entity.MemberRole;
import com.giapha.modules.auth.entity.MemberVerification;
import com.giapha.modules.auth.repository.MemberVerificationRepository;
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.FamilyQuery;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/**
 * Tình trạng thuộc dòng họ của người đang đăng nhập (FR-09, FR-10).
 *
 * <p>Tách khỏi MembershipService vì cần hỏi tên dòng họ và chi, mà module genealogy lại phụ thuộc MembershipService.
 * Không mở giao dịch chung: dòng họ hoặc chi đã xóa ném lỗi trong giao dịch riêng, ở đây bỏ qua được.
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

    /** Null khi chưa từng xin gia nhập, hoặc dòng họ của yêu cầu cũ đã bị xóa. */
    public MembershipResponse get() {
        MemberVerification latest = repository.findLatestByUserId(CurrentUser.require().userId()).orElse(null);
        if (latest == null) {
            return null;
        }
        String familyName = nullIfDeleted(() -> families.getFamily(latest.getFamilyId()).name());
        if (familyName == null) {
            return null;
        }
        UUID branchId = latest.getBranchId();
        String branchName = branchId == null ? null : nullIfDeleted(() -> branches.getBranch(branchId).name());
        boolean familyHead = latest.getRole() == MemberRole.BRANCH_ADMIN && branchId == null;
        return new MembershipResponse(latest.getStatus(), latest.getFamilyId(), familyName, branchId, branchName,
                latest.getRole().name(), familyHead, latest.getRejectReason(), latest.getId());
    }

    private static String nullIfDeleted(Supplier<String> name) {
        try {
            return name.get();
        } catch (ApiException ex) {
            if (ex.getCode() == ErrorCode.NOT_FOUND_001) {
                return null;
            }
            throw ex;
        }
    }
}
