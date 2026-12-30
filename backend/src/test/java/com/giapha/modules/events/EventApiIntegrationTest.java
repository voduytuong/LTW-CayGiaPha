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
import com.giapha.modules.genealogy.api.BranchQuery;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @SpyBean
    private MembershipQuery membershipQuery;
    @SpyBean
    private PersonQuery personQuery;
    @SpyBean
    private BranchQuery branchQuery;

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

    @Test
    void nguoiDuocGioPhaiCungHoVaDaMat() throws Exception {
        joinFamily(family);
        UUID otherFamily = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        UUID living = UUID.randomUUID();
        doReturn(person(stranger, otherFamily, true)).when(personQuery).getPerson(stranger);
        doReturn(person(living, family, false)).when(personQuery).getPerson(living);

        for (UUID personId : List.of(stranger, living)) {
            mvc.perform(post("/api/v1/events").with(TestLogin.as(user, "MEMBER"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"eventType":"ANNIVERSARY","title":"Giỗ cụ",
                                     "startAt":"2027-01-10T02:00:00Z","memorialPersonId":"%s"}
                                    """.formatted(personId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALID_001"));
        }
    }

    @Test
    void quanTriVienPhaiChonDongHo() throws Exception {
        mvc.perform(get("/api/v1/events").with(TestLogin.as(user, "SYSTEM_ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    @Test
    void truongChiKhongChuyenSuKienNguoiKhacRaCaHo() throws Exception {
        joinFamily(family);
        UUID branch = UUID.randomUUID();
        doReturn(new BranchQuery.BranchView(branch, family, "Chi 1", null, null, null))
                .when(branchQuery).getBranch(branch);
        doReturn(Set.of(branch)).when(branchQuery).getSubtreeIds(branch);
        String body = """
                {"eventType":"MEETING","title":"Họp chi","startAt":"2027-01-10T02:00:00Z","branchId":%s}
                """;
        String created = mvc.perform(post("/api/v1/events").with(TestLogin.as(user, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("\"" + branch + "\"")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.data.id");

        doReturn(new MembershipView(family, branch, "BRANCH_ADMIN")).when(membershipQuery).getMembership(any());
        mvc.perform(put("/api/v1/events/" + id).with(TestLogin.as(UUID.randomUUID(), "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("null")))
                .andExpect(status().isForbidden());
    }

    @Test
    void suKienBiAnThiNguoiTaoKhongXemKhongSuaDuoc() throws Exception {
        joinFamily(family);
        var creator = TestLogin.as(user, "MEMBER");
        String created = mvc.perform(post("/api/v1/events").with(creator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("2027-01-10T05:00:00Z")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.data.id");
        jdbc.update("update event set hidden_at = utc_timestamp() where id = ?", id);
        entityManager.clear();

        for (var request : List.of(get("/api/v1/events/" + id),
                put("/api/v1/events/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("2027-01-10T06:00:00Z")))) {
            mvc.perform(request.with(creator))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND_001"));
        }
    }

    private static PersonQuery.PersonView person(UUID id, UUID familyId, boolean deceased) {
        return new PersonQuery.PersonView(id, familyId, null, "Người thử", "MALE", 1900, null, deceased, null);
    }
}
