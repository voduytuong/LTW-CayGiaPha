package com.giapha.modules.events.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.events.dto.DateConversionResponse;
import com.giapha.modules.events.service.CalendarService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping("/convert")
    public ApiResponse<DateConversionResponse> convert(
            @RequestParam(name = "solarDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate solarDate,
            @RequestParam(name = "lunarDay", required = false) Integer lunarDay,
            @RequestParam(name = "lunarMonth", required = false) Integer lunarMonth,
            @RequestParam(name = "lunarYear", required = false) Integer lunarYear,
            @RequestParam(name = "leap", defaultValue = "false") boolean leap) {
        return ApiResponse.ok(calendarService.convert(solarDate, lunarDay, lunarMonth, lunarYear, leap));
    }
}
