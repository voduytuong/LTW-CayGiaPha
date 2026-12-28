package com.giapha.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi thống nhất theo Bảng 5.4 của SRS và docs/openapi/common.yaml.
 * Cần mã mới thì báo Người 6 trước, rồi thêm vào common.yaml và lớp này trong cùng PR.
 */
public enum ErrorCode {

    AUTH_001(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"),
    AUTH_002(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn"),
    AUTH_003(HttpStatus.FORBIDDEN, "Tài khoản đã bị khóa, hãy liên hệ Trưởng họ hoặc Quản trị viên"),
    PERM_001(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này"),
    PERM_002(HttpStatus.FORBIDDEN, "Tài khoản chưa được duyệt vào dòng họ nào"),
    VALID_001(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ"),
    NOT_FOUND_001(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên"),
    CONFLICT_001(HttpStatus.CONFLICT, "Dữ liệu bị trùng lặp hoặc không đúng trạng thái"),
    FILE_001(HttpStatus.PAYLOAD_TOO_LARGE, "Dung lượng tệp vượt quá giới hạn cho phép"),
    FILE_002(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Định dạng tệp không được hỗ trợ"),
    RATE_001(HttpStatus.TOO_MANY_REQUESTS, "Bạn thao tác quá nhanh, vui lòng thử lại sau"),
    SERVER_001(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống, vui lòng thử lại sau"),

    GEN_001(HttpStatus.CONFLICT, "Thành viên đã có cha hoặc mẹ ruột tương ứng"),
    GEN_002(HttpStatus.CONFLICT, "Quan hệ cha mẹ - con tạo vòng lặp tổ tiên");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
