package com.giapha.modules.events.api;

import com.giapha.common.calendar.LunarDate;
import java.time.LocalDate;

/** Cho module khác đổi ngày dương và âm (FR-59, FR-60). */
public interface LunarQuery {

    LunarDate toLunar(LocalDate solar);

    /** Ngày âm không tồn tại thì báo lỗi VALID_001. */
    LocalDate toSolar(LunarDate lunar);
}
