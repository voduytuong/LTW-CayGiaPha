package com.giapha.common.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Chuẩn hóa chữ để tìm kiếm không dấu và so email. */
public final class TextNormalizer {

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private TextNormalizer() {
    }

    /** "  Nguyễn   Văn Đức " thành "nguyen van duc", dùng cho cột search_name. */
    public static String toSearchName(String text) {
        if (text == null) {
            return "";
        }
        String withoutAccents = ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        // đ, Đ là chữ cái riêng, không tách được dấu bằng NFD.
        String latin = withoutAccents.replace('đ', 'd').replace('Đ', 'D');
        return SPACES.matcher(latin.strip()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    /** Cắt khoảng trắng hai đầu, đổi chữ thường (FR-01). Giữ null để Bean Validation báo thiếu email. */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
