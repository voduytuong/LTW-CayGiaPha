package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.util.TextNormalizer;
import com.giapha.modules.genealogy.dto.PersonRequest;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PersonServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    private static final PersonDates DATES = new PersonDates(java.util.Optional.empty());

    @ParameterizedTest
    @ValueSource(strings = {"nguyen van an", "Nguyễn Văn An", "NGUYEN VAN AN", "  Nguyễn  VĂN    An "})
    void sameSearchKey(String name) {
        assertThat(TextNormalizer.toSearchName(name)).isEqualTo("nguyen van an");
        assertThat(TextNormalizer.toSearchName("Đỗ Đức")).isEqualTo("do duc");
    }

    @Test
    void yearOnlyIsReservedForDeceasedAncestors() {
        assertThatThrownBy(() -> DATES.resolve(request(null, 1990), false, TODAY)).isInstanceOf(ApiException.class);
        assertThat(DATES.resolve(request(null, 1850), true, TODAY).year()).isEqualTo(1850);
        assertThat(DATES.resolve(request(null, 1850), true, TODAY).date()).isNull();
    }

    @Test
    void validateBothBoundariesAndMutuallyExclusiveFields() {
        assertThat(DATES.resolve(request(TODAY, null), false, TODAY).date()).isEqualTo(TODAY);
        assertThatThrownBy(() -> DATES.resolve(request(TODAY.plusDays(1), null), false, TODAY)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> DATES.resolve(request(TODAY, 2026), true, TODAY)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> DATES.resolve(request(null, null), true, TODAY)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> DATES.resolve(request(null, 2027), true, TODAY)).isInstanceOf(ApiException.class);
    }

    private PersonRequest request(LocalDate date, Integer year) {
        return new PersonRequest("Nguyễn Văn An", "MALE", date, null, year, null, null, null, null, null, null, null);
    }
}
