package com.giapha.common.web;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lớp bọc mọi phản hồi không phân trang.
 * Thành công ra {@code {success, data}}, lỗi ra {@code {success, error}}.
 */
public record ApiResponse<T>(boolean success, T data, ApiError error) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> fail(ApiError error) {
        return new ApiResponse<>(false, null, error);
    }

    /** Thành công luôn có data, kể cả null; lỗi thì không có data (docs/openapi/common.yaml). */
    @JsonValue
    Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("success", success);
        if (success) {
            json.put("data", data);
        } else {
            json.put("error", error);
        }
        return json;
    }
}
