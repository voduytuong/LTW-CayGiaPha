package com.giapha.modules.events;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.modules.auth.api.MembershipQuery;
import com.giapha.modules.auth.api.MembershipView;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** PermissionGuard chạy thật; chỉ giả lập việc người dùng thuộc dòng họ nào. */
@IntegrationTest
class EventApiIntegrationTest {

    private static final String BODY = """
            {"eventType":"MEETING","title":"Họp họ cuối năm",
             "startAt":"2027-01-10T02:00:00Z","endAt":"%s"}
            """;

    @Autowired
    private MockMvc mvc;
    @SpyBean
    private MembershipQuery membershipQuery;

    private final UUID user = UUID.randomUUID();
    private final UUID family = UUID.randomUUID();

    private void joinFamily(UUID familyId) {
        doReturn(new MembershipView(familyId, null, "MEMBER")).when(membershipQuery).getMembership(any());
    }

    @Test
    void taoXemXoaVaKhongLoSangDongHoKhac() throws Exception {
        joinFamily(family);
        String created = mvc.perform(post("/api/v1/events").with(TestLogin.as(user, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("2027-01-10T05:00:00Z")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdBy").value(user.toString()))
                .andExpect(jsonPath("$.data.lunarDate.canChi").value("Bính Ngọ"))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.data.id");

        mvc.perform(get("/api/v1/events").with(TestLogin.as(user, "MEMBER")))
                .andExpect(jsonPath("$.totalElements").value(1));

        // TC-EVT-04: người họ khác xem, sửa, xóa đều bị từ chối
        joinFamily(UUID.randomUUID());
        var stranger = TestLogin.as(UUID.randomUUID(), "MEMBER");
        for (var request : List.of(get("/api/v1/events/" + id), delete("/api/v1/events/" + id),
                put("/api/v1/events/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("2027-01-10T05:00:00Z")))) {
            mvc.perform(request.with(stranger))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("PERM_001"));
        }

        joinFamily(family);
        mvc.perform(delete("/api/v1/events/" + id).with(TestLogin.as(user, "MEMBER")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/events/" + id).with(TestLogin.as(user, "MEMBER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void thoiGianKetThucPhaiSauBatDau() throws Exception {
        joinFamily(family);
        mvc.perform(post("/api/v1/events").with(TestLogin.as(user, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("2027-01-10T01:00:00Z")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    @Test
    void soTrangQuaLonThiTra400() throws Exception {
        joinFamily(family);
        mvc.perform(get("/api/v1/events?page=2000000000").with(TestLogin.as(user, "MEMBER")))
                .andExpect(status().isBadRequest());
    }
}
