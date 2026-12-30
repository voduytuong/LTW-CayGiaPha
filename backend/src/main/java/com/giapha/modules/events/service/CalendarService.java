package com.giapha.modules.events.service;

import com.giapha.common.calendar.LunarCalendar;
import com.giapha.common.calendar.LunarDate;
import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.events.api.LunarQuery;
import com.giapha.modules.events.dto.DateConversionResponse;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class CalendarService implements LunarQuery {

    private final LunarCalendar calendar = new LunarCalendar();

    @Override
    public LunarDate toLunar(LocalDate solar) {
        try {
            return calendar.solarToLunar(solar);
        } catch (IllegalArgumentException ex) {
            throw ApiException.invalidField("solarDate", ex.getMessage());
        }
    }

    @Override
    public LocalDate toSolar(LunarDate lunar) {
        try {
            return calendar.lunarToSolar(lunar);
        } catch (IllegalArgumentException ex) {
            throw ApiException.invalidField("lunarDay", ex.getMessage());
        }
    }

    /** Nhận đúng một trong hai: solarDate, hoặc đủ lunarDay, lunarMonth, lunarYear. */
    public DateConversionResponse convert(LocalDate solarDate, Integer day, Integer month, Integer year,
                                          boolean leap) {
        boolean anyLunar = day != null || month != null || year != null;
        if (solarDate != null && !anyLunar) {
            return new DateConversionResponse(solarDate, DateConversionResponse.Lunar.of(toLunar(solarDate)));
        }
        if (solarDate == null && day != null && month != null && year != null) {
            LunarDate lunar = new LunarDate(day, month, year, leap);
            return new DateConversionResponse(toSolar(lunar), DateConversionResponse.Lunar.of(lunar));
        }
        throw new ApiException(ErrorCode.VALID_001,
                "Gửi ngày dương, hoặc đủ ngày, tháng, năm âm lịch");
    }
}
