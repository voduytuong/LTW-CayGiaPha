package com.giapha.modules.events.dto;

import com.giapha.common.calendar.LunarDate;
import java.time.LocalDate;

public record DateConversionResponse(LocalDate solarDate, Lunar lunarDate) {

    public record Lunar(int day, int month, int year, boolean leap, String canChi) {
        public static Lunar of(LunarDate date) {
            return new Lunar(date.day(), date.month(), date.year(), date.leap(), date.canChi());
        }
    }
}
