package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.dto.NotificationResponse;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.modules.community.realtime.SseEmitterRegistry;
import com.giapha.modules.community.service.NotificationService;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Kiểm thử tích hợp cấp vé SSE, mở luồng, kiểm tra bảo mật và gửi bù theo created_at (FR-73, FR-74, NFR-23, SRS-31). */
@IntegrationTest
class NotificationRealtimeIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private NotificationCommand notificationCommand;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private SseEmitterRegistry emitterRegistry;

    @Test
    void issueTicket_requiresBearerAuthAndReturns60sTicket() throws Exception {
        UUID userId = insertUser("ACTIVE");

        mvc.perform(post("/api/v1/notifications/stream-tickets"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        mvc.perform(post("/api/v1/notifications/stream-tickets").with(TestLogin.as(userId, "MEMBER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ticket").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresIn").value(60));
    }

    @Test
    void openStream_rejectsMissingInvalidAndLockedTicketsWithJson() throws Exception {
        // Thiếu vé với Accept: text/event-stream vẫn phải trả 401 AUTH_002 (không phải 406).
        mvc.perform(get("/api/v1/notifications/stream").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        // Vé sai định dạng trả 401 AUTH_002.
        mvc.perform(get("/api/v1/notifications/stream")
                        .param("ticket", "invalid.jwt.token")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        // Cấp vé khi còn ACTIVE, sau đó tài khoản bị khóa -> mở luồng trả 403 AUTH_003.
        UUID lockedUser = insertUser("ACTIVE");
        String ticket = issueTicketFor(lockedUser);
        jdbc.update("UPDATE users SET status = 'LOCKED', lock_reason = 'Kiểm thử khóa' WHERE id = ?",
                lockedUser.toString());

        mvc.perform(get("/api/v1/notifications/stream")
                        .param("ticket", ticket)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_003"));
    }

    @Test
    void openStream_replaysMissedNotificationsOrderedByCreatedAtAndIsolatedByUser() throws Exception {
        UUID familyId = insertFamily("Họ Nguyễn SSE");
        UUID userA = insertUser("ACTIVE");
        UUID userB = insertUser("ACTIVE");

        UUID n1 = notificationCommand.create(
                familyId, userA, NotificationType.POST_COMMENTED, "Thông báo 1", null, Map.of("postId", "p1"));
        UUID n2 = notificationCommand.create(
                familyId, userA, NotificationType.COMMENT_REPLIED, "Thông báo 2", null, Map.of("postId", "p1"));
        UUID n3 = notificationCommand.create(
                familyId, userA, NotificationType.ANNOUNCEMENT_PUBLISHED, "Thông báo 3", null, null);
        UUID otherUserNotif = notificationCommand.create(
                familyId, userB, NotificationType.POST_COMMENTED, "Của người B", null, null);

        jdbc.update("UPDATE notification SET created_at = '2027-01-02 08:00:00' WHERE id = ?", n1.toString());
        jdbc.update("UPDATE notification SET created_at = '2027-01-02 08:01:00' WHERE id = ?", n2.toString());
        jdbc.update("UPDATE notification SET created_at = '2027-01-02 08:02:00' WHERE id = ?", n3.toString());
        jdbc.update("UPDATE notification SET created_at = '2027-01-02 08:00:30' WHERE id = ?",
                otherUserNotif.toString());
        entityManager.clear();

        // Kiểm tra hàm gửi bù: chỉ trả n2 rồi n3 theo thứ tự created_at tăng dần, không lặp n1, không lẫn userB.
        List<NotificationResponse> missed = notificationService.findMissedForReplay(userA, n1.toString());
        assertThat(missed).extracting(NotificationResponse::id).containsExactly(n2, n3);

        // Dùng lastEventId của userB không làm lộ dữ liệu.
        assertThat(notificationService.findMissedForReplay(userA, otherUserNotif.toString())).isEmpty();

        // Mở luồng SSE thật qua MockMvc với vé hợp lệ và lastEventId = n1.
        String ticket = issueTicketFor(userA);
        MvcResult result = mvc.perform(get("/api/v1/notifications/stream")
                        .param("ticket", ticket)
                        .param("lastEventId", n1.toString())
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getHeader("X-Accel-Buffering")).isEqualTo("no");
        assertThat(emitterRegistry.activeConnectionCount(userA)).isGreaterThanOrEqualTo(1);
        emitterRegistry.disconnectUser(userA);
    }

    private String issueTicketFor(UUID userId) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/notifications/stream-tickets").with(TestLogin.as(userId, "MEMBER")))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("ticket").asText();
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertUser(String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth, status,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử SSE', 'nguoi thu sse', '1990-01-01',"
                        + " ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@sse-test.example.com", status);
        return id;
    }
}
