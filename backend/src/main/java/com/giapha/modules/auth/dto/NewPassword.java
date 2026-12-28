package com.giapha.modules.auth.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * Mật khẩu mới: từ 8 đến 72 ký tự và không quá 72 byte UTF-8 (SRS-39), vì BCrypt chỉ nhận tối đa 72 byte.
 * Dùng cho đăng ký, đổi và đặt lại mật khẩu. Giá trị null do @NotNull báo.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = NewPassword.Validator.class)
public @interface NewPassword {

    int MIN_CHARACTERS = 8;
    int MAX_CHARACTERS = 72;
    int MAX_BYTES = 72;

    String message() default "Mật khẩu từ 8 đến 72 ký tự";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<NewPassword, String> {

        /** BCrypt không nhận mật khẩu dài hơn mức này. */
        public static boolean exceedsBcryptLimit(String password) {
            return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
        }

        @Override
        public boolean isValid(String password, ConstraintValidatorContext context) {
            if (password == null) {
                return true;
            }
            int characters = password.codePointCount(0, password.length());
            if (characters < MIN_CHARACTERS || characters > MAX_CHARACTERS) {
                return false;
            }
            if (exceedsBcryptLimit(password)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate("Mật khẩu quá dài, hãy bớt ký tự hoặc bớt chữ có dấu")
                        .addConstraintViolation();
                return false;
            }
            return true;
        }
    }
}
