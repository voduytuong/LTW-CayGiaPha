package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.modules.community.service.MediaStorage;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

/** Kiểm thử tích hợp API /api/v1/media: tải lên, đọc tệp, chặn khác dòng họ và tệp sai (NFR-20). */
@IntegrationTest
class MediaApiIntegrationTest {

    private static final int BYTES_PER_MB = 1024 * 1024;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MediaStorage mediaStorage;
    @Autowired
    private EntityManager entityManager;

    private final List<String> storedKeys = new ArrayList<>();

    @AfterEach
    void cleanUploadedFiles() {
        for (String key : storedKeys) {
            mediaStorage.deleteQuietly(key);
        }
        storedKeys.clear();
    }

    @Test
    void uploadAndDownload_sameFamilySucceeds_anonymousAndOtherFamilyRejected() throws Exception {
        UUID familyA = insertFamily("Họ Nguyễn");
        UUID familyB = insertFamily("Họ Trần");
        UUID memberA = insertMember(familyA, "MEMBER");
        UUID memberB = insertMember(familyB, "MEMBER");
        UUID outsider = insertUserOnly();

        byte[] pngBytes = validPng();
        MockMultipartFile uploadFile = new MockMultipartFile(
                "file", "25.12.2026 họp họ.png", "image/png", pngBytes);

        // Chưa vào dòng họ nào bị từ chối bằng PERM_002.
        mvc.perform(multipart("/api/v1/media").file(uploadFile)
                        .param("purpose", "POST")
                        .with(TestLogin.as(outsider, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_002"));

        String responseBody = mvc.perform(multipart("/api/v1/media").file(uploadFile)
                        .param("purpose", "POST")
                        .with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.mimeType").value("image/png"))
                .andExpect(jsonPath("$.data.originalName").value("25.12.2026 họp họ.png"))
                .andExpect(jsonPath("$.data.fileSize").value(pngBytes.length))
                .andReturn().getResponse().getContentAsString();

        String mediaId = JsonPath.read(responseBody, "$.data.id");
        String url = JsonPath.read(responseBody, "$.data.url");
        assertThat(url).isEqualTo("/api/v1/media/" + mediaId + "/content");

        String storageKey = jdbc.queryForObject(
                "SELECT storage_key FROM media WHERE id = ?", String.class, mediaId);
        storedKeys.add(storageKey);
        assertThat(storageKey).matches("[0-9a-f-]{36}\\.png");

        // Cùng dòng họ đọc được nguyên vẹn tệp kèm header chống đoán MIME.
        mvc.perform(get(url).with(TestLogin.as(memberA, "MEMBER")))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(pngBytes));

        // Chưa đăng nhập nhận 401 AUTH_002.
        mvc.perform(get(url))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        // Người dòng họ B đọc tệp của dòng họ A nhận 403 PERM_001.
        mvc.perform(get(url).with(TestLogin.as(memberB, "MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    @Test
    void upload_fakeJpgAndOversizedImage_returnFile002AndFile001() throws Exception {
        UUID family = insertFamily("Họ Lê");
        UUID member = insertMember(family, "MEMBER");

        byte[] exeBytes = new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        MockMultipartFile fakeJpg = new MockMultipartFile("file", "anh.jpg", "image/jpeg", exeBytes);

        mvc.perform(multipart("/api/v1/media").file(fakeJpg)
                        .param("purpose", "POST")
                        .with(TestLogin.as(member, "MEMBER")))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("FILE_002"));

        byte[] oversizedJpeg = new byte[5 * BYTES_PER_MB + 1];
        oversizedJpeg[0] = (byte) 0xFF;
        oversizedJpeg[1] = (byte) 0xD8;
        oversizedJpeg[2] = (byte) 0xFF;
        oversizedJpeg[3] = (byte) 0xE0;
        MockMultipartFile largeJpg = new MockMultipartFile(
                "file", "anh-lon.jpg", "image/jpeg", oversizedJpeg);

        mvc.perform(multipart("/api/v1/media").file(largeJpg)
                        .param("purpose", "POST")
                        .with(TestLogin.as(member, "MEMBER")))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error.code").value("FILE_001"));
    }

    @Test
    void upload_validPdfForHeritage_returnsCreated() throws Exception {
        UUID family = insertFamily("Họ Phạm");
        UUID member = insertMember(family, "MEMBER");

        byte[] pdfBytes = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile pdf = new MockMultipartFile(
                "file", "gia-pha-co.pdf", "application/pdf", pdfBytes);

        String body = mvc.perform(multipart("/api/v1/media").file(pdf)
                        .param("purpose", "HERITAGE")
                        .with(TestLogin.as(member, "MEMBER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mimeType").value("application/pdf"))
                .andReturn().getResponse().getContentAsString();

        String mediaId = JsonPath.read(body, "$.data.id");
        String storageKey = jdbc.queryForObject(
                "SELECT storage_key FROM media WHERE id = ?", String.class, mediaId);
        storedKeys.add(storageKey);
        assertThat(storageKey).matches("[0-9a-f-]{36}\\.pdf");
    }

    @Test
    void upload_isAuditedWithActorAndFamily() throws Exception {
        UUID family = insertFamily("Họ Đỗ");
        UUID member = insertMember(family, "MEMBER");

        String mediaId = uploadPng(member, "MEMBER", null);
        entityManager.flush();

        assertThat(jdbc.queryForMap("SELECT action, target_type, family_id, actor_user_id FROM audit_log"
                + " WHERE target_id = ?", mediaId))
                .containsEntry("action", "MEDIA_UPLOADED")
                .containsEntry("target_type", "MEDIA")
                .containsEntry("family_id", family.toString())
                .containsEntry("actor_user_id", member.toString());
    }

    @Test
    void upload_systemAdminChoosesFamily_memberCannot() throws Exception {
        UUID familyA = insertFamily("Họ Bùi");
        UUID familyB = insertFamily("Họ Đặng");
        UUID admin = insertUserOnly();
        UUID memberA = insertMember(familyA, "MEMBER");
        MockMultipartFile png = new MockMultipartFile("file", "a.png", "image/png", validPng());

        mvc.perform(multipart("/api/v1/media").file(png).with(TestLogin.as(admin, "SYSTEM_ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"))
                .andExpect(jsonPath("$.error.details.familyId").exists());
        mvc.perform(multipart("/api/v1/media").file(png).param("familyId", UUID.randomUUID().toString())
                        .with(TestLogin.as(admin, "SYSTEM_ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND_001"));

        assertThat(familyOf(uploadPng(admin, "SYSTEM_ADMIN", familyB))).isEqualTo(familyB.toString());
        // Thành viên gửi mã dòng họ khác thì tệp vẫn thuộc dòng họ của mình.
        assertThat(familyOf(uploadPng(memberA, "MEMBER", familyB))).isEqualTo(familyA.toString());
    }

    private String uploadPng(UUID userId, String role, UUID familyId) throws Exception {
        var request = multipart("/api/v1/media")
                .file(new MockMultipartFile("file", "a.png", "image/png", validPng()))
                .param("purpose", "POST");
        if (familyId != null) {
            request.param("familyId", familyId.toString());
        }
        String body = mvc.perform(request.with(TestLogin.as(userId, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String mediaId = JsonPath.read(body, "$.data.id");
        storedKeys.add(jdbc.queryForObject("SELECT storage_key FROM media WHERE id = ?", String.class, mediaId));
        return mediaId;
    }

    private String familyOf(String mediaId) {
        return jdbc.queryForObject("SELECT family_id FROM media WHERE id = ?", String.class, mediaId);
    }

    private UUID insertFamily(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, ?, UTC_TIMESTAMP(), UTC_TIMESTAMP())", id.toString(), name);
        return id;
    }

    private UUID insertUserOnly() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                id.toString(), id + "@media-test.example.com");
        return id;
    }

    private UUID insertMember(UUID familyId, String role) {
        UUID userId = insertUserOnly();
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, branch_id, role, status, created_at,"
                        + " updated_at) VALUES (?, ?, ?, NULL, ?, 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), userId.toString(), familyId.toString(), role);
        return userId;
    }

    private static byte[] validPng() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01
        };
    }
}
