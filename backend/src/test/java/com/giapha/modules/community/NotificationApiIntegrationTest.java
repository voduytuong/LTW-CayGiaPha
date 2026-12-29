package com.giapha.modules.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.modules.community.api.NotificationCommand;
import com.giapha.modules.community.entity.NotificationType;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Kiểm thử tích hợp API /api/v1/notifications và NotificationCommand (FR-71, FR-72). */
@IntegrationTest
class NotificationApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private NotificationCommand notificationCommand;

    @Test
    void listUnreadCountAndMarkRead_isolatedAcrossUsersAndFamilies() throws Exception {
        UUID familyA = insertFamily("Họ Nguyễn");
        UUID familyB = insertFamily("Họ Trần");
        UUID userA = insertUser();
        UUID userB = insertUser();

        UUID firstId = notificationCommand.create(
                familyA,
                userA,
                NotificationType.POST_COMMENTED,
                "Bình luận mới",
                "Nguyễn Văn An đã bình luận bài viết của bạn.",
                Map.of("postId", "p-100"));
        UUID secondId = notificationCommand.create(
                familyA,
                userA,
                NotificationType.ANNIVERSARY_UPCOMING,
                "Sắp đến ngày giỗ",
                "Còn 7 ngày đến ngày giỗ cụ Tổ.",
                Map.of("eventId", "e-200"));
        // Đặt lệch thời gian tạo để thứ tự mới nhất lên đầu ổn định.
        jdbc.update("UPDATE notification SET created_at = '2026-12-29 09:00:00' WHERE id = ?", firstId.toString());
        jdbc.update("UPDATE notification SET created_at = '2026-12-29 10:00:00' WHERE id = ?", secondId.toString());
        entityManager.clear();

        notificationCommand.createBulk(
                familyB,
                List.of(userB),
                NotificationType.JOIN_REQUEST_APPROVED,
                "Đã duyệt gia nhập",
                null,
                Map.of("familyId", familyB.toString()));

        // Chưa đăng nhập nhận 401 AUTH_002.
        mvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        // Số chưa đọc ban đầu của userA là 2.
        mvc.perform(get("/api/v1/notifications/unread-count").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(2));

        // Danh sách phân trang đúng định dạng phẳng và có trường isRead.
        mvc.perform(get("/api/v1/notifications").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.data[0].id").value(secondId.toString()))
                .andExpect(jsonPath("$.data[0].notificationType").value("ANNIVERSARY_UPCOMING"))
                .andExpect(jsonPath("$.data[0].isRead").value(false))
                .andExpect(jsonPath("$.data[0].payload.eventId").value("e-200"));

        // userB không được đánh dấu đã đọc thông báo của userA (403 PERM_001).
        mvc.perform(patch("/api/v1/notifications/" + firstId + "/read").with(TestLogin.as(userB, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        // userA đánh dấu đã đọc 1 thông báo -> còn 1 chưa đọc.
        mvc.perform(patch("/api/v1/notifications/" + firstId + "/read").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mvc.perform(get("/api/v1/notifications/unread-count").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        mvc.perform(get("/api/v1/notifications").param("unreadOnly", "true").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].id").value(secondId.toString()));

        // Đánh dấu tất cả đã đọc của userA không ảnh hưởng số chưa đọc của userB.
        mvc.perform(patch("/api/v1/notifications/read-all").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/notifications/unread-count").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(jsonPath("$.data.unreadCount").value(0));
        mvc.perform(get("/api/v1/notifications/unread-count").with(TestLogin.as(userB, "MEMBER")))
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        // Kích thước trang vượt giới hạn 100 trả 400 VALID_001.
        mvc.perform(get("/api/v1/notifications").param("size", "200").with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));

        // Số trang quá lớn làm vị trí bắt đầu vượt kiểu int: trả 400, không phải 500.
        mvc.perform(get("/api/v1/notifications").param("page", String.valueOf(Integer.MAX_VALUE)).param("size", "100")
                        .with(TestLogin.as(userA, "MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.page").exists());
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@notif-test.example.com");
        return id;
    }
}
