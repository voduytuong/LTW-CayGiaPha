package com.giapha.modules.auth.dto;

import com.giapha.modules.auth.entity.RoleName;
import com.giapha.modules.auth.entity.UserStatus;
import java.util.UUID;

/**
 * Điều kiện lọc tài khoản; trường null thì bỏ qua.
 *
 * @param q          từ khóa trong họ tên (không phân biệt dấu) hoặc email
 * @param role       MEMBER là tài khoản không phải Quản trị viên, vì tài khoản nào cũng có vai trò MEMBER
 * @param familyId   chỉ tài khoản đã được duyệt vào dòng họ này
 * @param familyHead true là chỉ lấy Trưởng họ
 */
public record AdminUserFilter(String q, UserStatus status, RoleName role, UUID familyId, boolean familyHead) {
}
