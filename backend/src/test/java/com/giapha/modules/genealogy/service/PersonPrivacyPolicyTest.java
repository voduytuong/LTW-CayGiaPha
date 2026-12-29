package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PersonPrivacyPolicyTest {
    @Test
    void sixteenthBirthdayAndUnknownDay() {
        LocalDate today = LocalDate.of(2026, 12, 29);
        LocalDate birthday = today.minusYears(16);
        assertThat(PersonAccess.isChild(birthday, null, today)).isFalse();
        assertThat(PersonAccess.isChild(birthday.plusDays(1), null, today)).isTrue();
        assertThat(PersonAccess.isChild(null, 2010, today)).isTrue();
        assertThat(PersonAccess.isChild(null, 1900, today)).isFalse();
        assertThat(PersonAccess.isChild(null, null, today)).isTrue();
    }
}
