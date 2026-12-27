package com.giapha.modules.auth.service;

import java.util.List;
import java.util.Set;

/** Giá trị cho phép của từng khóa cấu hình. */
final class ConfigRules {

    private static final Set<String> IMAGE_TYPES = Set.of("jpg", "png", "webp");
    private static final Set<String> APPROVAL_MODES = Set.of("MANUAL", "FAMILY_HEAD_ONLY");

    private ConfigRules() {
    }

    /** Trả câu báo lỗi, hoặc null khi giá trị hợp lệ. */
    static String check(String key, String value) {
        return switch (key) {
            case "app.name" -> value.isEmpty() || value.length() > 100 ? "Phải có từ 1 đến 100 ký tự" : null;
            case "upload.max_image_mb" -> integerBetween(value, 1, 5);
            case "upload.allowed_image_types" -> IMAGE_TYPES.containsAll(List.of(value.split(",", -1)))
                    ? null : "Chỉ gồm jpg, png, webp, cách nhau bằng dấu phẩy";
            case "membership.approval_mode" -> APPROVAL_MODES.contains(value)
                    ? null : "Chỉ nhận MANUAL hoặc FAMILY_HEAD_ONLY";
            case "auth.access_token_minutes" -> integerBetween(value, 1, 60);
            case "auth.refresh_token_days" -> integerBetween(value, 1, 30);
            default -> null;
        };
    }

    private static String integerBetween(String value, int min, int max) {
        String error = "Phải là số nguyên từ " + min + " đến " + max;
        if (!value.matches("\\d{1,4}")) {
            return error;
        }
        int number = Integer.parseInt(value);
        return number < min || number > max ? error : null;
    }
}
