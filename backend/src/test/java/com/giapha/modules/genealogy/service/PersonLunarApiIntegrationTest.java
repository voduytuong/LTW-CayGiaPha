package com.giapha.modules.genealogy.service;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class PersonLunarApiIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate db;

    @Test
    void savesSolarDateAndReturnsVietnameseLunarBirthday() throws Exception {
        UUID family = UUID.randomUUID();
        db.update("insert into family(id,name,created_at,updated_at) values (?,'Họ thử',now(),now())", family.toString());
        String payload = """
                {"fullName":"An","gender":"OTHER","birthLunarDate":{"day":1,"month":1,"year":2024,"leap":false}}
                """;
        mvc.perform(post("/api/v1/families/{id}/persons", family)
                        .with(TestLogin.as(UUID.randomUUID(), "SYSTEM_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.birthDate").value("2024-02-10"))
                .andExpect(jsonPath("$.data.birthLunarDate.day").value(1))
                .andExpect(jsonPath("$.data.birthLunarDate.month").value(1))
                .andExpect(jsonPath("$.data.birthLunarDate.year").value(2024))
                .andExpect(jsonPath("$.data.birthLunarDate.leap").value(false));
    }

    @Test
    void stillReturnsSolarBirthdayBeforeFirstSupportedTet() throws Exception {
        UUID family = UUID.randomUUID();
        db.update("insert into family(id,name,created_at,updated_at) values (?,'Họ thử',now(),now())", family.toString());
        String payload = """
                {"fullName":"An","gender":"OTHER","birthDate":"1800-01-24","isDeceased":true}
                """;
        mvc.perform(post("/api/v1/families/{id}/persons", family)
                        .with(TestLogin.as(UUID.randomUUID(), "SYSTEM_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.birthDate").value("1800-01-24"))
                .andExpect(jsonPath("$.data.birthLunarDate").doesNotHaveJsonPath());
    }
}
