package com.giapha.common.audit;

/** Mã hành động ghi vào audit_log.action. Module cần mã mới thì thêm vào đúng nhóm của mình. */
public enum AuditAction {

    // Tài khoản và đăng nhập
    USER_REGISTERED,
    USER_UPDATED,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGIN_BLOCKED,
    PASSWORD_CHANGED,
    PASSWORD_RESET_CODE_ISSUED,
    PASSWORD_RESET,

    // Quản trị
    USER_LOCKED,
    USER_UNLOCKED,
    ROLE_CHANGED,
    MEMBERSHIP_ASSIGNED,
    CONFIG_CHANGED,

    // Tệp tải lên
    MEDIA_UPLOADED,

    // Bài viết
    POST_CREATED,
    POST_UPDATED,
    POST_DELETED,

    // Dòng họ
    FAMILY_CREATED,
    FAMILY_UPDATED,
    FAMILY_DELETED,
    // Chi họ
    BRANCH_CREATED,
    BRANCH_UPDATED,
    BRANCH_DELETED,

    // Hồ sơ thành viên
    PERSON_CREATED,
    PERSON_UPDATED,
    PERSON_DELETED,
    // Sự kiện
    EVENT_CREATED,
    EVENT_UPDATED,
    EVENT_DELETED,
    PERSON_MARKED_DECEASED,
    PERSON_DEATH_MARK_CLEARED,
    DEATH_REPORT_CREATED,
    DEATH_REPORT_CONFIRMED,
    DEATH_REPORT_EXPIRED
}
