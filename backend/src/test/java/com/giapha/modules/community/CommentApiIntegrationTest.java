package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.modules.community.api.MediaCommand;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Kiểm thử tích hợp API bình luận 1 cấp (FR-67, FR-77, SRS-30) và MediaCommand. */
@IntegrationTest
class CommentApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private MediaCommand mediaCommand;

    @Test
    void commentAndOneLevelReply_enforcesRulesNotificationsAndIsolation() throws Exception {
        UUID familyA = insertFamily("Họ Nguyễn Bình Luận");
        UUID familyB = insertFamily("Họ Trần Khác Họ");
        UUID authorA = insertUser("Nguyễn Tác Giả");
        UUID memberA = insertUser("Nguyễn Thành Viên");
        UUID otherFamilyUser = insertUser("Trần Khác Họ");
        insertMembership(authorA, familyA, null, "BRANCH_ADMIN");
        insertMembership(memberA, familyA, null, "MEMBER");
        insertMembership(otherFamilyUser, familyB, null, "MEMBER");

        UUID postId = insertPost(familyA, authorA, "Bài viết để kiểm thử bình luận");

        // 1. Thành viên A bình luận bài viết -> 201 và tạo thông báo POST_COMMENTED cho tác giả bài.
        MvcResult rootRes = mvc.perform(post("/api/v1/posts/" + postId + "/comments")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("content", "Ảnh đẹp quá!"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.parentCommentId").value(nullValue()))
                .andExpect(jsonPath("$.data.authorName").value("Nguyễn Thành Viên"))
                .andReturn();
        String rootCommentId = extractId(rootRes);

        Integer postCommentedNotifs = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE recipient_user_id = ? AND notification_type = 'POST_COMMENTED'",
                Integer.class, authorA.toString());
        assertThat(postCommentedNotifs).isEqualTo(1);

        // 2. Tác giả trả lời bình luận gốc (cấp 1) -> 201 và tạo COMMENT_REPLIED cho thành viên A.
        MvcResult replyRes = mvc.perform(post("/api/v1/posts/" + postId + "/comments")
                        .with(TestLogin.as(authorA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "parentCommentId", rootCommentId,
                                "content", "Cảm ơn bạn nhé"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.parentCommentId").value(rootCommentId))
                .andReturn();
        String replyCommentId = extractId(replyRes);

        Integer replyNotifs = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE recipient_user_id = ? AND notification_type = 'COMMENT_REPLIED'",
                Integer.class, memberA.toString());
        assertThat(replyNotifs).isEqualTo(1);

        // 3. Trả lời vào bình luận cấp 1 (tạo cấp 2) -> bị chặn 400 VALID_001 (SRS-30).
        mvc.perform(post("/api/v1/posts/" + postId + "/comments")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "parentCommentId", replyCommentId,
                                "content", "Cấp 2 không hợp lệ"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));

        // 4. Danh sách bình luận và commentCount trên GET /posts/{id} khớp đúng 2.
        mvc.perform(get("/api/v1/posts/" + postId + "/comments").with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mvc.perform(get("/api/v1/posts/" + postId).with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(2));

        // 5. Người họ B không xem, không bình luận, không xóa được (403 PERM_001).
        mvc.perform(get("/api/v1/posts/" + postId + "/comments").with(TestLogin.as(otherFamilyUser, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        mvc.perform(delete("/api/v1/comments/" + rootCommentId).with(TestLogin.as(otherFamilyUser, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        // 6. Xóa bình luận gốc -> xóa mềm luôn bình luận trả lời con, commentCount về 0.
        mvc.perform(delete("/api/v1/comments/" + rootCommentId).with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/posts/" + postId + "/comments").with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void mediaCommand_attachDeleteByOwnerAndCleanupOrphaned() {
        UUID familyId = insertFamily("Họ Media Command");
        UUID ownerId = UUID.randomUUID();
        UUID attachedMediaId = insertMedia(familyId, "EVENT", null, "2027-01-01 10:00:00");
        UUID orphanOldId = insertMedia(familyId, "POST", null, "2026-12-20 10:00:00");

        mediaCommand.attachToOwner(familyId, "EVENT", ownerId, List.of(attachedMediaId));
        String storedOwner = jdbc.queryForObject(
                "SELECT owner_id FROM media WHERE id = ?", String.class, attachedMediaId.toString());
        assertThat(storedOwner).isEqualTo(ownerId.toString());

        int cleaned = mediaCommand.cleanupOrphaned(Instant.parse("2026-12-31T00:00:00Z"));
        assertThat(cleaned).isGreaterThanOrEqualTo(1);
        Integer orphanDeleted = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, orphanOldId.toString());
        assertThat(orphanDeleted).isEqualTo(1);

        mediaCommand.deleteByOwner(familyId, "EVENT", ownerId);
        Integer ownerDeleted = jdbc.queryForObject(
                "SELECT COUNT(*) FROM media WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, attachedMediaId.toString());
        assertThat(ownerDeleted).isEqualTo(1);
    }

    private String extractId(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("id").asText();
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertUser(String fullName) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', ?, 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@comment-test.example.com", fullName);
        return id;
    }

    private void insertMembership(UUID userId, UUID familyId, UUID branchId, String role) {
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(),
                branchId != null ? branchId.toString() : null, role);
    }

    private UUID insertPost(UUID familyId, UUID authorId, String content) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO post (id, family_id, author_id, post_type, audience, content,"
                        + " created_at, updated_at) VALUES (?, ?, ?, 'NORMAL', 'FAMILY', ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), familyId.toString(), authorId.toString(), content);
        return id;
    }

    private UUID insertMedia(UUID familyId, String ownerType, UUID ownerId, String createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO media (id, family_id, owner_type, owner_id, storage_key, original_name,"
                        + " mime_type, file_size, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, 'sample.png', 'image/png', 1024, ?, ?)",
                id.toString(), familyId.toString(), ownerType, ownerId != null ? ownerId.toString() : null,
                id + ".png", createdAt, createdAt);
        return id;
    }
}
