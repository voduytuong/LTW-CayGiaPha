package com.giapha.common.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class LunarCalendarTest {

    private final LunarCalendar calendar = new LunarCalendar();

    @Test
    void khopToanBoDuLieuChuan() throws IOException {
        List<String> lines = Files.readAllLines(Path.of("../docs/testdata/lunar-calendar.csv"));
        assertEquals(202, lines.size());
        for (String line : lines.subList(1, lines.size())) {
            String[] cell = line.split(",", -1);
            int year = Integer.parseInt(cell[0]);
            LocalDate expected = LocalDate.parse(cell[2]);
            for (String item : cell[5].split(" ")) {
                String[] part = item.split(":");
                boolean leap = part[0].endsWith("N");
                int month = Integer.parseInt(part[0].replace("N", ""));
                int length = Integer.parseInt(part[1]);

                LunarDate first = new LunarDate(1, month, year, leap);
                LunarDate last = new LunarDate(length, month, year, leap);
                assertEquals(expected, calendar.lunarToSolar(first), line);
                assertEquals(first, calendar.solarToLunar(expected), line);
                assertEquals(last, calendar.solarToLunar(expected.plusDays(length - 1L)), line);
                assertEquals(length, calendar.monthLength(year, month, leap), line);
                expected = expected.plusDays(length);
            }
        }
    }

    @Test
    void tetAtSuuVaBinhNgo() {
        assertEquals(LocalDate.of(1985, 1, 21),
                calendar.lunarToSolar(new LunarDate(1, 1, 1985, false)));
        assertEquals(LocalDate.of(2026, 2, 17),
                calendar.lunarToSolar(new LunarDate(1, 1, 2026, false)));
        assertEquals("Ất Sửu", new LunarDate(1, 1, 1985, false).canChi());
    }

    @Test
    void ngayKhongTonTaiThiBaoLoi() {
        // Tháng 3 âm năm 2027 chỉ có 29 ngày
        assertThrows(IllegalArgumentException.class,
                () -> calendar.lunarToSolar(new LunarDate(30, 3, 2027, false)));
        // Năm 2026 không có tháng nhuận
        assertThrows(IllegalArgumentException.class,
                () -> calendar.lunarToSolar(new LunarDate(1, 6, 2026, true)));
        assertThrows(IllegalArgumentException.class,
                () -> calendar.solarToLunar(LocalDate.of(1799, 12, 31)));
    }

    @Test
    void doiNguocDuocMoiNgayTrongKhoangHoTro() {
        LocalDate first = calendar.lunarToSolar(new LunarDate(1, 1, 1800, false));
        int length = calendar.monthLength(2199, 12, false);
        LunarDate lastLunar = new LunarDate(length, 12, 2199, false);
        LocalDate last = calendar.lunarToSolar(lastLunar);

        assertEquals(LocalDate.of(1800, 1, 25), first);
        assertEquals(new LunarDate(1, 1, 1800, false), calendar.solarToLunar(first));
        assertEquals(lastLunar, calendar.solarToLunar(last));

        // Trước Tết 1800 là năm âm 1799, sau tháng Chạp 2199 là năm âm 2200: ngoài khoảng ở cả hai chiều
        assertThrows(IllegalArgumentException.class,
                () -> calendar.solarToLunar(first.minusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> calendar.solarToLunar(last.plusDays(1)));
        assertThrows(IllegalArgumentException.class,
                () -> calendar.solarToLunar(LocalDate.MAX));
    }
}
