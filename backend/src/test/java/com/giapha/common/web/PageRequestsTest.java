package com.giapha.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class PageRequestsTest {

    private static final Map<String, String> COLUMNS = Map.of("fullName", "searchName", "createdAt", "createdAt");

    /** Xếp thêm theo mã: nhiều dòng cùng giây mà thiếu bước này thì lật trang bị trùng hoặc sót dòng. */
    @Test
    void sortsByMappedColumnThenById() {
        PageRequest page = PageRequests.of(2, 50, "fullName,asc", COLUMNS);

        assertThat(page.getPageNumber()).isEqualTo(2);
        assertThat(page.getPageSize()).isEqualTo(50);
        assertThat(page.getSort()).isEqualTo(Sort.by(Sort.Order.asc("searchName"), Sort.Order.asc("id")));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "-1 | 20  | createdAt,desc    | page",
        "0  | 0   | createdAt,desc    | size",
        "0  | 101 | createdAt,desc    | size",
        "2147483647 | 100 | createdAt,desc | page",
        "0  | 20  | passwordHash,desc | sort",
        "0  | 20  | createdAt         | sort",
        "0  | 20  | createdAt,up      | sort"
    })
    void rejectsValuesOutsideTheContract(int page, int size, String sort, String field) {
        assertThatThrownBy(() -> PageRequests.of(page, size, sort, COLUMNS))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getDetails()).containsOnlyKeys(field));
    }
}
