package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Kiểm thử tích hợp API /api/v1/posts: phân quyền, gắn ảnh, nhật ký và chặn chéo dòng họ (FR-65). */
@IntegrationTest
class PostApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    void crudPostWithImageAndAuditLog_worksForOwnerAndBlocksUnauthorizedUsers() throws Exception {
        UUID familyA = insertFamily("Họ Nguyễn");
        UUID familyB = insertFamily("Họ Trần");
        UUID branchA1 = insertBranch(familyA, "Chi 1");

        UUID familyHeadA = insertMember(familyA, null, "BRANCH_ADMIN", "Nguyễn Văn Trưởng");
        UUID branchHeadA = insertMember(familyA, branchA1, "BRANCH_ADMIN", "Nguyễn Văn Chi");
        UUID memberA = insertMember(familyA, branchA1, "MEMBER", "Nguyễn Văn Thành");
        UUID anotherMemberA = insertMember(familyA, branchA1, "MEMBER", "Nguyễn Thị Bình");
        UUID strangerHeadB = insertMember(familyB, null, "BRANCH_ADMIN", "Trần Văn Lạ");

        UUID ownImageId = insertMedia(familyA, memberA, "image/jpeg", null);
        UUID otherUsersImageId = insertMedia(familyA, anotherMemberA, "image/jpeg", null);
        UUID pdfMediaId = insertMedia(familyA, memberA, "application/pdf", null);

        // Thành viên thường không được đăng Tin tức (NEWS).
        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NEWS","audience":"FAMILY","content":"Tin tức thử"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        // Trưởng chi đăng được Tin tức (NEWS).
        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(branchHeadA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NEWS","audience":"FAMILY","content":"Tin tức từ Trưởng chi"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.postType").value("NEWS"))
                .andExpect(jsonPath("$.data.authorName").value("Nguyễn Văn Chi"));

        // Tuần 2 chưa lọc BRANCH/DESCENDANTS -> trả 400 VALID_001.
        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NORMAL","audience":"BRANCH","content":"Bài riêng chi"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"))
                .andExpect(jsonPath("$.error.details.audience").exists());

        // Không được gắn ảnh do người khác tải lên (403 PERM_001) hoặc tệp PDF (400 VALID_001).
        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postType\":\"NORMAL\",\"audience\":\"FAMILY\",\"content\":\"Gắn nhầm\",\"mediaIds\":[\""
                                + otherUsersImageId + "\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postType\":\"NORMAL\",\"audience\":\"FAMILY\",\"content\":\"Kèm PDF\",\"mediaIds\":[\""
                                + pdfMediaId + "\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));

        // Thành viên đăng bài thường kèm ảnh của chính mình -> 201 Created, gắn owner_id và ghi POST_CREATED.
        String createdJson = mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postType\":\"NORMAL\",\"audience\":\"FAMILY\",\"content\":\"Ảnh họp họ\",\"mediaIds\":[\""
                                + ownImageId + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.authorName").value("Nguyễn Văn Thành"))
                .andExpect(jsonPath("$.data.media[0].id").value(ownImageId.toString()))
                .andExpect(jsonPath("$.data.reactionCount").value(0))
                .andExpect(jsonPath("$.data.reactionCounts.LIKE").value(0))
                .andReturn().getResponse().getContentAsString();
        String postId = JsonPath.read(createdJson, "$.data.id");

        String attachedOwnerId = jdbc.queryForObject(
                "SELECT owner_id FROM media WHERE id = ?", String.class, ownImageId.toString());
        assertThat(attachedOwnerId).isEqualTo(postId);

        // Ảnh đã gắn cho bài trên không được gắn lại cho bài khác.
        mvc.perform(post("/api/v1/posts")
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"postType\":\"NORMAL\",\"audience\":\"FAMILY\",\"content\":\"Gắn lại ảnh cũ\",\"mediaIds\":[\""
                                + ownImageId + "\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));

        // Lọc danh sách bài viết theo postType=NEWS chỉ trả 1 bài; họ B không thấy bài họ A.
        mvc.perform(get("/api/v1/posts").param("postType", "NEWS").with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].postType").value("NEWS"));

        mvc.perform(get("/api/v1/posts").with(TestLogin.as(strangerHeadB, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Số trang quá lớn trả 400 thay vì 500.
        mvc.perform(get("/api/v1/posts")
                        .param("page", String.valueOf(Integer.MAX_VALUE))
                        .with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details.page").exists());

        // Chặn chéo dòng họ (NFR-17 / SRS-06): Trưởng họ B xem, sửa, xóa bài họ A đều nhận PERM_001.
        mvc.perform(get("/api/v1/posts/" + postId).with(TestLogin.as(strangerHeadB, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        mvc.perform(patch("/api/v1/posts/" + postId)
                        .with(TestLogin.as(strangerHeadB, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NORMAL","audience":"FAMILY","content":"Sửa chéo họ"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
        mvc.perform(delete("/api/v1/posts/" + postId).with(TestLogin.as(strangerHeadB, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        // Sửa bài: chỉ tác giả được sửa (kể cả Trưởng họ A cũng không sửa bài của thành viên khác).
        mvc.perform(patch("/api/v1/posts/" + postId)
                        .with(TestLogin.as(familyHeadA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NORMAL","audience":"FAMILY","content":"Trưởng họ sửa hộ"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        mvc.perform(patch("/api/v1/posts/" + postId)
                        .with(TestLogin.as(memberA, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"postType":"NORMAL","audience":"FAMILY","content":"Ảnh họp họ (đã cập nhật)"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("Ảnh họp họ (đã cập nhật)"));

        // Xóa bài: thành viên khác không xóa được; Trưởng họ A xóa được và ghi nhật ký đủ 3 hành động.
        mvc.perform(delete("/api/v1/posts/" + postId).with(TestLogin.as(anotherMemberA, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));

        mvc.perform(delete("/api/v1/posts/" + postId).with(TestLogin.as(familyHeadA, "MEMBER")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/posts/" + postId).with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND_001"));

        entityManager.flush();
        Integer auditCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE target_type = 'POST' AND target_id = ?"
                        + " AND action IN ('POST_CREATED', 'POST_UPDATED', 'POST_DELETED')",
                Integer.class, postId);
        assertThat(auditCount).isEqualTo(3);
    }

    @Test
    void postsOfTheSameSecondKeepOneOrderAcrossPages() throws Exception {
        UUID family = insertFamily("Họ Nguyễn");
        UUID member = insertMember(family, null, "MEMBER", "Nguyễn Văn Thành");
        for (int i = 0; i < 30; i++) {
            insertPost(family, member);
        }

        List<String> ids = new ArrayList<>();
        for (int page = 0; page < 5; page++) {
            ids.addAll(JsonPath.read(mvc.perform(get("/api/v1/posts").param("size", "7")
                            .param("page", String.valueOf(page)).with(TestLogin.as(member, "MEMBER")))
                    .andReturn().getResponse().getContentAsString(), "$.data[*].id"));
        }

        // Cùng created_at thì xếp theo mã; không có thứ tự cố định thì sang trang có thể trùng hoặc sót bài.
        assertThat(ids).hasSize(30).doesNotHaveDuplicates().isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void deletingAPostAlsoDeletesItsImages() throws Exception {
        UUID family = insertFamily("Họ Nguyễn");
        UUID member = insertMember(family, null, "MEMBER", "Nguyễn Văn Thành");
        UUID postId = insertPost(family, member);
        UUID image = insertMedia(family, member, "image/jpeg", postId);
        UUID imageOfOtherPost = insertMedia(family, member, "image/jpeg", insertPost(family, member));

        mvc.perform(delete("/api/v1/posts/" + postId).with(TestLogin.as(member, "MEMBER")))
                .andExpect(status().isOk());

        entityManager.flush();
        assertThat(jdbc.queryForList("SELECT id FROM media WHERE family_id = ? AND deleted_at IS NOT NULL",
                String.class, family.toString())).containsExactly(image.toString())
                .doesNotContain(imageOfOtherPost.toString());
    }

    private UUID insertPost(UUID familyId, UUID authorId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO post (id, family_id, author_id, content, created_at, updated_at)"
                        + " VALUES (?, ?, ?, 'Bài thử', '2026-12-29 10:00:00', '2026-12-29 10:00:00')",
                id.toString(), familyId.toString(), authorId.toString());
        return id;
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertBranch(UUID familyId, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO branch (id, family_id, name, created_at, updated_at)"
                + " VALUES (?, ?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), familyId.toString(), name);
        return id;
    }

    private UUID insertMember(UUID familyId, UUID branchId, String role, String fullName) {
        UUID userId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', ?, 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                userId.toString(), userId + "@post-test.example.com", fullName);
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, ?, ?, 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(),
                branchId == null ? null : branchId.toString(), role);
        return userId;
    }

    private UUID insertMedia(UUID familyId, UUID uploaderId, String mimeType, UUID ownerId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO media (id, family_id, owner_type, owner_id, storage_key, original_name,"
                        + " mime_type, file_size, created_at, updated_at, created_by)"
                        + " VALUES (?, ?, 'POST', ?, ?, 'anh.jpg', ?, 1024, UTC_TIMESTAMP(), UTC_TIMESTAMP(), ?)",
                id.toString(), familyId.toString(), ownerId == null ? null : ownerId.toString(),
                id + ".jpg", mimeType, uploaderId.toString());
        return id;
    }
}
