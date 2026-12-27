package com.giapha.common.web;

import java.util.List;
import org.springframework.data.domain.Page;

/** Phản hồi của danh sách có phân trang; {@code page} bắt đầu từ 0. */
public record PageResponse<T>(boolean success, List<T> data, int page, int size,
                              int totalPages, long totalElements) {

    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(true, page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalPages(), page.getTotalElements());
    }
}
