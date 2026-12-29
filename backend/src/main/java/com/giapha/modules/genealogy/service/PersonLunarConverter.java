package com.giapha.modules.genealogy.service;

import com.giapha.common.calendar.LunarCalendar;
import com.giapha.common.calendar.LunarDate;
import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** Dùng bộ đổi lịch Việt Nam dùng chung, UTC+7 (FR-60). */
@Component
public class PersonLunarConverter implements PersonDates.Converter {
    private final LunarCalendar calendar = new LunarCalendar();

    @Override
    public LocalDate toSolar(Lunar date) {
        return calendar.lunarToSolar(new LunarDate(date.day(), date.month(), date.year(), date.leap()));
    }

    @Override
    public Lunar toLunar(LocalDate date) {
        // FR-59 giới hạn theo năm âm, kể cả tháng Chạp 2199 rơi vào đầu năm dương 2200.
        try {
            LunarDate lunar = calendar.solarToLunar(date);
            return new Lunar(lunar.day(), lunar.month(), lunar.year(), lunar.leap());
        } catch (IllegalArgumentException outsideSupportedYears) {
            return null;
        }
    }
}
