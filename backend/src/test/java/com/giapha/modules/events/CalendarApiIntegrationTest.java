package com.giapha.modules.events;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class CalendarApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private void expect(String query, String path, String value) throws Exception {
        mvc.perform(get("/api/v1/calendar/convert?" + query).with(TestLogin.as(UUID.randomUUID(), "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(path).value(value));
    }

    private void expectInvalid(String query) throws Exception {
        mvc.perform(get("/api/v1/calendar/convert?" + query).with(TestLogin.as(UUID.randomUUID(), "MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    @Test
    void haiMocTet() throws Exception {
        expect("lunarDay=1&lunarMonth=1&lunarYear=1985", "$.data.solarDate", "1985-01-21");
        expect("lunarDay=1&lunarMonth=1&lunarYear=2026", "$.data.solarDate", "2026-02-17");
        expect("solarDate=1985-01-21", "$.data.lunarDate.canChi", "Ất Sửu");
    }

    @Test
    void thieuThuaHoacNgayKhongTonTaiThiTra400() throws Exception {
        expectInvalid("lunarDay=30&lunarMonth=3&lunarYear=2027");
        expectInvalid("lunarDay=1&lunarMonth=1");
        expectInvalid("solarDate=1985-01-21&lunarDay=1&lunarMonth=1&lunarYear=1985");
        expectInvalid("");
    }
}
