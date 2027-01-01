package com.giapha.common.web;

import com.giapha.common.exception.ApiException;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Đọc ba tham số page, size, sort của danh sách có phân trang; sai thì trả 400 kèm tên tham số. */
public final class PageRequests {

    private static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    /**
     * @param sort    dạng "tên trường,asc" hoặc "tên trường,desc"
     * @param columns các trường được phép xếp: tên trong API ứng với tên thuộc tính của entity
     */
    public static PageRequest of(int page, int size, String sort, Map<String, String> columns) {
        if (size < 1 || size > MAX_SIZE) {
            throw ApiException.invalidField("size", "Số dòng mỗi trang từ 1 đến " + MAX_SIZE);
        }
        if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
            throw ApiException.invalidField("page", "Trang không hợp lệ, trang đầu là 0");
        }
        String[] order = sort.split(",", -1);
        String column = columns.get(order[0]);
        if (order.length != 2 || column == null || !(order[1].equals("asc") || order[1].equals("desc"))) {
            throw ApiException.invalidField("sort", "Dùng một trong các trường "
                    + columns.keySet().stream().sorted().collect(Collectors.joining(", ")) + ", theo asc hoặc desc");
        }
        // Xếp thêm theo mã để các dòng bằng nhau không đổi chỗ giữa hai trang.
        return PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(order[1]), column).and(Sort.by("id")));
    }
}
