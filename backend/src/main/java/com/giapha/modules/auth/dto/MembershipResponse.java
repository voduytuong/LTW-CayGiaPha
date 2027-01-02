package com.giapha.modules.auth.dto;

import java.util.UUID;

/**
 * Tư cách của tài khoản trong dòng họ, gồm cả yêu cầu đang chờ hoặc bị từ chối.
 *
 * @param familyHead   là Trưởng họ, tức BRANCH_ADMIN không gán chi
 * @param rejectReason có khi status là REJECTED
 */
public record MembershipResponse(String status, UUID familyId, String familyName, UUID branchId, String branchName,
                                 String role, boolean familyHead, String rejectReason,
                                 UUID requestId) {
}
