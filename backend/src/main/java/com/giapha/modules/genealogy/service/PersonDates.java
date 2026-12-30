package com.giapha.modules.genealogy.service;

import com.giapha.common.exception.ApiException;
import com.giapha.modules.genealogy.dto.PersonRequest;
import com.giapha.modules.genealogy.dto.PersonRequest.Lunar;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class PersonDates {
    public interface Converter {
        LocalDate toSolar(Lunar date);
        Lunar toLunar(LocalDate date);
    }

    private final Optional<Converter> converter;

    public PersonDates(Optional<Converter> converter) {
        this.converter = converter;
    }

    public record Birth(LocalDate date, Integer year) {}

    public Birth resolve(PersonRequest request, boolean deceased, LocalDate today) {
        LocalDate date = request.birthDate();
        Integer year = request.birthYear();
        Lunar lunar = request.birthLunarDate();
        if ((date == null ? 0 : 1) + (year == null ? 0 : 1) + (lunar == null ? 0 : 1) != 1) {
            throw ApiException.invalidField("birthDate", "Chọn đúng một cách nhập ngày sinh hoặc năm sinh");
        }
        if (year != null) {
            if (!deceased) {
                throw ApiException.invalidField("birthDate", "Người còn sống cần ngày sinh đầy đủ");
            }
            if (year < 1 || year > today.getYear()) {
                throw ApiException.invalidField("birthYear", "Năm sinh không hợp lệ");
            }
        }
        if (lunar != null) {
            Converter calendar = converter.orElseThrow(() ->
                    ApiException.invalidField("birthLunarDate", "Chưa có bộ đổi lịch âm, vui lòng nhập ngày dương"));
            try {
                date = calendar.toSolar(lunar);
            } catch (IllegalArgumentException ex) {
                throw ApiException.invalidField("birthLunarDate", "Ngày âm hoặc tháng nhuận không hợp lệ");
            }
        }
        if (date != null && (date.getYear() < 1000 || date.isAfter(today))) {
            throw ApiException.invalidField(lunar == null ? "birthDate" : "birthLunarDate",
                    "Ngày sinh nằm ngoài khoảng hỗ trợ hoặc sau hôm nay");
        }
        return new Birth(date, year);
    }

    public Lunar lunar(LocalDate date) {
        return date == null ? null : converter.map(c -> c.toLunar(date)).orElse(null);
    }
}
