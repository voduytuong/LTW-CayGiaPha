package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PersonLunarConverterTest {
    private final PersonLunarConverter converter = new PersonLunarConverter();

    @Test
    void vietnameseNewYearRoundTrip() {
        LocalDate tet = LocalDate.of(2024, 2, 10);
        Lunar newYear = new Lunar(1, 1, 2024, false);
        assertThat(converter.toSolar(newYear)).isEqualTo(tet);
        assertThat(converter.toLunar(tet)).isEqualTo(newYear);
        assertThat(converter.toLunar(LocalDate.of(1700, 1, 1))).isNull();
        assertThatThrownBy(() -> converter.toSolar(new Lunar(1, 1, 2024, true)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void usesLunarYearBoundaries() {
        LocalDate tet = LocalDate.of(1800, 1, 25);
        assertThat(converter.toLunar(tet.minusDays(1))).isNull();
        assertThat(converter.toLunar(tet)).isEqualTo(new Lunar(1, 1, 1800, false));
        LocalDate lastMonth = LocalDate.of(2200, 1, 15);
        Lunar lunar = converter.toLunar(lastMonth);
        assertThat(lunar.year()).isEqualTo(2199);
        assertThat(converter.toSolar(lunar)).isEqualTo(lastMonth);
        assertThat(converter.toLunar(LocalDate.of(2200, 3, 1))).isNull();
    }
}
