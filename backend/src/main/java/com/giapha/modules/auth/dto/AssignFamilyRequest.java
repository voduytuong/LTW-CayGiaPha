package com.giapha.modules.auth.dto;

import com.giapha.modules.auth.entity.MemberRole;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** @param branchId có thể null; BRANCH_ADMIN không kèm chi là Trưởng họ (SRS-17) */
public record AssignFamilyRequest(
        @NotNull(message = "Bạn chưa chọn dòng họ")
        UUID familyId,

        UUID branchId,

        @NotNull(message = "Bạn chưa chọn vai trò")
        MemberRole role) {
}
