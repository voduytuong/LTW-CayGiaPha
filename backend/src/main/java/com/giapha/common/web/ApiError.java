package com.giapha.common.web;

import java.util.Map;

/**
 * Phần {@code error} của phản hồi lỗi.
 *
 * @param details đối tượng "tên trường: câu báo lỗi", null khi lỗi không gắn với trường nào
 */
public record ApiError(String code, String message, Map<String, String> details) {
}
