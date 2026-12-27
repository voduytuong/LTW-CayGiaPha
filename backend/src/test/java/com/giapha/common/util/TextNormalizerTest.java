package com.giapha.common.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TextNormalizerTest {

    @ParameterizedTest
    @CsvSource({
            "Nguyễn Văn Đức, nguyen van duc",
            "ĐẶNG THỊ ÁNH NGUYỆT, dang thi anh nguyet",
            "'  Lê   Quý  Đôn ', le quy don",
            "Trần Ưng Ổn, tran ung on"
    })
    void searchNameDropsAccentsCaseAndExtraSpaces(String input, String expected) {
        assertThat(TextNormalizer.toSearchName(input)).isEqualTo(expected);
    }

    @Test
    void searchNameIsSameForPrecomposedAndDecomposedInput() {
        // Bàn phím macOS gửi chữ có dấu ở dạng tách rời (NFD).
        String decomposed = Normalizer.normalize("Nguyễn Thị Hồng", Normalizer.Form.NFD);

        assertThat(TextNormalizer.toSearchName(decomposed)).isEqualTo("nguyen thi hong");
    }

    @Test
    void searchNameOfNullIsEmpty() {
        assertThat(TextNormalizer.toSearchName(null)).isEmpty();
    }

    @Test
    void emailIsTrimmedAndLowercased() {
        assertThat(TextNormalizer.normalizeEmail(" Le.Van.Cuong@Example.com ")).isEqualTo("le.van.cuong@example.com");
    }

    @Test
    void nullEmailStaysNullSoValidationCanReportIt() {
        assertThat(TextNormalizer.normalizeEmail(null)).isNull();
    }
}
