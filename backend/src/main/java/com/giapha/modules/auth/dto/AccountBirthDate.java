package com.giapha.modules.auth.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Ngày sinh của chủ tài khoản: đủ 16 tuổi tính đến hôm nay theo giờ Việt Nam. Giá trị null do @NotNull báo. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = AccountBirthDate.Validator.class)
public @interface AccountBirthDate {

    String message() default "Bạn cần từ 16 tuổi trở lên để đăng ký";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<AccountBirthDate, LocalDate> {

        private static final int MIN_AGE = 16;
        private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
        /** Chặn năm gõ nhầm như 0095; không ai còn sống sinh trước mốc này. */
        private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

        private final Clock clock;

        public Validator(Clock clock) {
            this.clock = clock;
        }

        @Override
        public boolean isValid(LocalDate birthDate, ConstraintValidatorContext context) {
            if (birthDate == null) {
                return true;
            }
            if (birthDate.isBefore(EARLIEST)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate("Ngày sinh không hợp lệ").addConstraintViolation();
                return false;
            }
            LocalDate today = LocalDate.now(clock.withZone(VIETNAM));
            return !birthDate.isAfter(today.minusYears(MIN_AGE));
        }
    }
}
