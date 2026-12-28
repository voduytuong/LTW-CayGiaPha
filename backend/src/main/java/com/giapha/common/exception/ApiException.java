package com.giapha.common.exception;

import java.util.Map;

/**
 * Lỗi nghiệp vụ. Service ném lớp này, {@link GlobalExceptionHandler} đổi thành phản hồi lỗi;
 * Controller không tự tạo phản hồi lỗi.
 */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, String> details;
    private final Integer retryAfterSeconds;

    /** Lỗi dùng câu báo mặc định của mã. */
    public ApiException(ErrorCode code) {
        this(code, code.defaultMessage());
    }

    /** Lỗi có câu báo riêng, không gắn với trường nào. */
    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    /** Lỗi có câu báo riêng, kèm chi tiết "tên trường: câu báo". */
    public ApiException(ErrorCode code, String message, Map<String, String> details) {
        this(code, message, details, null);
    }

    private ApiException(ErrorCode code, String message, Map<String, String> details, Integer retryAfterSeconds) {
        super(message);
        this.code = code;
        this.details = details;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /** 400 VALID_001, câu báo hiện dưới đúng ô nhập. */
    public static ApiException invalidField(String field, String message) {
        return new ApiException(ErrorCode.VALID_001, ErrorCode.VALID_001.defaultMessage(), Map.of(field, message));
    }

    /** 429 RATE_001 kèm tiêu đề Retry-After. */
    public static ApiException rateLimited(int retryAfterSeconds) {
        return new ApiException(ErrorCode.RATE_001, ErrorCode.RATE_001.defaultMessage(), null, retryAfterSeconds);
    }

    public ErrorCode getCode() {
        return code;
    }

    public Map<String, String> getDetails() {
        return details;
    }

    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
