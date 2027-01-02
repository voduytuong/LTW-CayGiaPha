package com.giapha.modules.auth.entity;

import java.util.Collection;

/** Vai trò hệ thống. Vai trò trong từng dòng họ nằm ở member_verification. */
public enum RoleName {
    MEMBER,
    SYSTEM_ADMIN;

    /** Vai trò ghi vào nhật ký khi một tài khoản có cả hai. */
    public static RoleName highestOf(Collection<RoleName> roles) {
        return roles.contains(SYSTEM_ADMIN) ? SYSTEM_ADMIN : MEMBER;
    }
}
