package com.giapha.common.calendar;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Đổi dương lịch sang âm lịch Việt Nam và ngược lại (FR-59), giờ UTC+7.
 * Thuật toán của Hồ Ngọc Đức:
 * https://informatik.uni-leipzig.de/%7Educ/amlich/calrules_en.html
 */
public class LunarCalendar {

    public static final int MIN_YEAR = 1800;
    public static final int MAX_YEAR = 2199;

    private static final double TIME_ZONE = 7.0;
    private static final long JDN_OF_EPOCH = 2440588L;

    private record Month(int number, boolean leap, long firstDay, int length) {}

    private final Map<Integer, List<Month>> cache = new ConcurrentHashMap<>();

    /**
     * Ném IllegalArgumentException nếu ngày thuộc năm âm ngoài khoảng hỗ trợ. Khoảng tính theo năm âm, từ Tết 1800
     * đến hết tháng Chạp 2199, nên ngày nào đổi được sang âm thì cũng đổi ngược lại được.
     */
    public LunarDate solarToLunar(LocalDate solar) {
        long jdn = solar.toEpochDay() + JDN_OF_EPOCH;
        int firstYear = Math.max(solar.getYear() - 1, MIN_YEAR);
        for (int year = Math.min(solar.getYear(), MAX_YEAR); year >= firstYear; year--) {
            for (Month m : months(year)) {
                if (jdn >= m.firstDay() && jdn < m.firstDay() + m.length()) {
                    int day = (int) (jdn - m.firstDay()) + 1;
                    return new LunarDate(day, m.number(), year, m.leap());
                }
            }
        }
        throw outOfRange();
    }

    /** Ném IllegalArgumentException nếu ngày âm không tồn tại, không tự đổi sang ngày khác. */
    public LocalDate lunarToSolar(LunarDate lunar) {
        checkYear(lunar.year());
        Month m = find(lunar.year(), lunar.month(), lunar.leap());
        if (lunar.day() < 1 || lunar.day() > m.length()) {
            throw new IllegalArgumentException("Tháng âm này không có ngày " + lunar.day());
        }
        return LocalDate.ofEpochDay(m.firstDay() + lunar.day() - 1 - JDN_OF_EPOCH);
    }

    /** Số ngày (29 hoặc 30) của một tháng âm. */
    public int monthLength(int year, int month, boolean leap) {
        checkYear(year);
        return find(year, month, leap).length();
    }

    private Month find(int year, int month, boolean leap) {
        return months(year).stream()
                .filter(m -> m.number() == month && m.leap() == leap)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Năm " + year + " không có tháng " + month + (leap ? " nhuận" : "")));
    }

    private static void checkYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw outOfRange();
        }
    }

    private static IllegalArgumentException outOfRange() {
        return new IllegalArgumentException(
                "Chỉ đổi được từ năm âm " + MIN_YEAR + " đến " + MAX_YEAR);
    }

    /** Các tháng của một năm âm: ghép từ hai chu kỳ tháng 11 âm liên tiếp. */
    private List<Month> months(int year) {
        return cache.computeIfAbsent(year, y -> {
            List<Month> result = new ArrayList<>();
            for (int cycle = y; cycle <= y + 1; cycle++) {
                int from = month11(cycle - 1);
                int count = month11(cycle) - from;
                long[] starts = new long[count + 1];
                for (int i = 0; i <= count; i++) {
                    starts[i] = newMoonDay(from + i);
                }
                int leapIndex = -1;
                if (count == 13) {
                    for (int i = 1; i < 13; i++) {
                        if (majorTerm(starts[i]) == majorTerm(starts[i + 1])) {
                            leapIndex = i;
                            break;
                        }
                    }
                }
                for (int i = 0; i < count; i++) {
                    int offset = i - (leapIndex >= 0 && i >= leapIndex ? 1 : 0);
                    int number = (11 + offset - 1) % 12 + 1;
                    int lunarYear = number >= 11 && offset < 2 ? cycle - 1 : cycle;
                    if (lunarYear == y) {
                        int length = (int) (starts[i + 1] - starts[i]);
                        result.add(new Month(number, i == leapIndex, starts[i], length));
                    }
                }
            }
            return List.copyOf(result);
        });
    }

    /** Số thứ tự điểm sóc bắt đầu tháng 11 âm của năm dương đã cho. */
    private static int month11(int year) {
        long lastDay = LocalDate.of(year, 12, 31).toEpochDay() + JDN_OF_EPOCH;
        int k = (int) Math.floor((lastDay - 2415021) / 29.530588853);
        return majorTerm(newMoonDay(k)) >= 9 ? k - 1 : k;
    }

    private static long newMoonDay(int k) {
        double t = k / 1236.85;
        double t2 = t * t;
        double t3 = t2 * t;
        double jd = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3;
        jd += 0.00033 * sin(166.56 + 132.87 * t - 0.009173 * t2);
        double m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3;
        double p = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3;
        double f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3;
        double c = (0.1734 - 0.000393 * t) * sin(m) + 0.0021 * sin(2 * m)
                - 0.4068 * sin(p) + 0.0161 * sin(2 * p) - 0.0004 * sin(3 * p)
                + 0.0104 * sin(2 * f) - 0.0051 * sin(m + p) - 0.0074 * sin(m - p)
                + 0.0004 * sin(2 * f + m) - 0.0004 * sin(2 * f - m) - 0.0006 * sin(2 * f + p)
                + 0.0010 * sin(2 * f - p) + 0.0005 * sin(2 * p + m);
        double deltaT = t < -11
                ? 0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
                : -0.000278 + 0.000265 * t + 0.000262 * t2;
        return (long) Math.floor(jd + c - deltaT + 0.5 + TIME_ZONE / 24);
    }

    /** Cung hoàng đạo 30 độ của mặt trời lúc 0 giờ ngày đó, dùng để tìm trung khí. */
    private static int majorTerm(long jdn) {
        double t = (jdn - 0.5 - TIME_ZONE / 24 - 2451545) / 36525;
        double t2 = t * t;
        double m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2;
        double l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2;
        double dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(m)
                + (0.019993 - 0.000101 * t) * sin(2 * m) + 0.000290 * sin(3 * m);
        double longitude = ((l0 + dl) % 360 + 360) % 360;
        return (int) (longitude / 30);
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }
}
