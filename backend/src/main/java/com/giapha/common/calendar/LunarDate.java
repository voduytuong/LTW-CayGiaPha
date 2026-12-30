package com.giapha.common.calendar;

/** Ngày âm lịch Việt Nam. leap = true nếu thuộc tháng nhuận. */
public record LunarDate(int day, int month, int year, boolean leap) {

    private static final String[] CAN =
            {"Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý"};
    private static final String[] CHI =
            {"Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi"};

    /** Can chi của năm âm, ví dụ 1985 là "Ất Sửu". */
    public String canChi() {
        return CAN[Math.floorMod(year - 4, 10)] + " " + CHI[Math.floorMod(year - 4, 12)];
    }
}
