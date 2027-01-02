package com.giapha.modules.genealogy.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.giapha.modules.genealogy.dto.MarkDeathRequest.Anniversary;
import jakarta.validation.Validation;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DeathRequestValidationTest {
    @Test
    void directMarkAcceptsOneSolarDateOrAnAnniversaryWithoutAYear() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new MarkDeathRequest(
                    LocalDate.of(1985, 1, 21), null, null, null, null))).isEmpty();
            assertThat(validator.validate(new MarkDeathRequest(
                    null, null, new Anniversary(1, 1, false), null, null))).isEmpty();
            assertThat(validator.validate(new MarkDeathRequest(
                    LocalDate.of(1985, 1, 21), null, new Anniversary(1, 1, false), null, null)))
                    .isNotEmpty();
        }
    }

    @Test
    void reportRequiresExactlyOneFullDeathDate() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new DeathReportRequest(LocalDate.of(1985, 1, 21), null))).isEmpty();
            assertThat(validator.validate(new DeathReportRequest(null, null))).isNotEmpty();
        }
    }
}
