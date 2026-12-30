package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Kiểm thử tích hợp API /api/v1/posts/{id}/reactions: thả, đổi, bỏ và chặn chéo dòng họ (FR-68). */
@IntegrationTest
class ReactionApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void upsertSwitchRemoveAndReAddReaction_worksAndBlocksOtherFamily() throws Exception {
        UUID familyA = insertFamily("Họ Nguyễn");
        UUID familyB = insertFamily("Họ Trần");
        UUID memberA1 = insertMember(familyA);
        UUID memberA2 = insertMember(familyA);
        UUID strangerB = insertMember(familyB);
        UUID postId = insertPost(familyA, memberA1);

        // Chưa đăng nhập -> 401 AUTH_002.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LIKE\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        // Người dòng họ khác thả hoặc bỏ cảm xúc -> 403 PERM_001.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(strangerB, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LIKE\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        mvc.perform(delete("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(strangerB, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        // Thả LIKE -> tổng 1.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LIKE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.myReaction").value("LIKE"))
                .andExpect(jsonPath("$.data.reactionCounts.LIKE").value(1));

        // Đổi sang LOVE -> vẫn chỉ có 1 bản ghi đang hiệu lực cho memberA1.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"LOVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.myReaction").value("LOVE"))
                .andExpect(jsonPath("$.data.reactionCounts.LIKE").value(0))
                .andExpect(jsonPath("$.data.reactionCounts.LOVE").value(1));

        // Thành viên thứ 2 thả HAHA -> tổng 2; GET /posts/{id} trả đúng myReaction và reactionCounts.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA2, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"HAHA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.reactionCounts.LOVE").value(1))
                .andExpect(jsonPath("$.data.reactionCounts.HAHA").value(1));

        mvc.perform(get("/api/v1/posts/" + postId).with(TestLogin.as(memberA1, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reactionCount").value(2))
                .andExpect(jsonPath("$.data.myReaction").value("LOVE"))
                .andExpect(jsonPath("$.data.reactionCounts.LOVE").value(1))
                .andExpect(jsonPath("$.data.reactionCounts.HAHA").value(1));

        // Bỏ cảm xúc -> gọi lần 2 vẫn trả 200; sau đó thả lại SAD được nhờ active_key về NULL.
        mvc.perform(delete("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER")))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER")))
                .andExpect(status().isOk());

        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"SAD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.myReaction").value("SAD"))
                .andExpect(jsonPath("$.data.reactionCounts.SAD").value(1));

        Integer activeForMemberA1 = jdbc.queryForObject(
                "SELECT COUNT(*) FROM reaction WHERE post_id = ? AND user_id = ? AND deleted_at IS NULL",
                Integer.class, postId.toString(), memberA1.toString());
        assertThat(activeForMemberA1).isEqualTo(1);

        // Loại cảm xúc sai -> 400 VALID_001.
        mvc.perform(put("/api/v1/posts/" + postId + "/reactions")
                        .with(TestLogin.as(memberA1, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reactionType\":\"ANGRY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertMember(UUID familyId) {
        UUID userId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                userId.toString(), userId + "@reaction-test.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, role, status, created_at, updated_at)"
                        + " VALUES (?, ?, ?, 'MEMBER', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString());
        return userId;
    }

    private UUID insertPost(UUID familyId, UUID authorId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO post (id, family_id, author_id, content, created_at, updated_at)"
                + " VALUES (?, ?, ?, 'Bài thử cảm xúc', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), familyId.toString(), authorId.toString());
        return id;
    }
}
