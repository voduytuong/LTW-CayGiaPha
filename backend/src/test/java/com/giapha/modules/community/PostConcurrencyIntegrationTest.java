package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Yêu cầu đến trong lúc giao dịch khác đang ghi cùng bài viết hoặc cùng ảnh phải chờ rồi đọc lại (FR-65). Mỗi yêu cầu
 * cần giao dịch riêng nên lớp này không bọc giao dịch của kiểm thử, dữ liệu thử tự xóa sau mỗi ca.
 */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PostConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private final String familyId = UUID.randomUUID().toString();
    private final UUID author = UUID.randomUUID();
    private final String postId = UUID.randomUUID().toString();
    private final String imageId = UUID.randomUUID().toString();

    @BeforeEach
    void insertPostAndUnattachedImage() {
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", familyId);
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                author.toString(), author + "@post-test.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, role, status, created_at, updated_at)"
                        + " VALUES (?, ?, ?, 'MEMBER', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), author.toString(), familyId);
        jdbc.update("INSERT INTO post (id, family_id, author_id, content, created_at, updated_at)"
                + " VALUES (?, ?, ?, 'Bài gốc', UTC_TIMESTAMP(), UTC_TIMESTAMP())", postId, familyId, author.toString());
        jdbc.update("INSERT INTO media (id, family_id, owner_type, storage_key, mime_type, file_size, created_at,"
                        + " updated_at, created_by) VALUES (?, ?, 'POST', ?, 'image/jpeg', 1024, UTC_TIMESTAMP(),"
                        + " UTC_TIMESTAMP(), ?)", imageId, familyId, imageId + ".jpg", author.toString());
    }

    @AfterEach
    void deleteTestData() {
        for (String table : new String[]{"audit_log", "media", "post", "member_verification"}) {
            jdbc.update("DELETE FROM " + table + " WHERE family_id = ?", familyId);
        }
        jdbc.update("DELETE FROM users WHERE id = ?", author.toString());
        jdbc.update("DELETE FROM family WHERE id = ?", familyId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"deleted_at", "hidden_at"})
    void editingDoesNotRestoreAPostBeingRemoved(String removedAt) throws Exception {
        int status = whileUncommitted("UPDATE post SET " + removedAt + " = UTC_TIMESTAMP() WHERE id = '" + postId + "'",
                patch("/api/v1/posts/" + postId).content("""
                        {"audience":"FAMILY","content":"Bản sửa"}
                        """));

        assertThat(status).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT " + removedAt + " IS NOT NULL FROM post WHERE id = ?",
                Boolean.class, postId)).isTrue();
    }

    @Test
    void deletingAPostBeingDeletedIsNotLoggedTwice() throws Exception {
        int status = whileUncommitted("UPDATE post SET deleted_at = UTC_TIMESTAMP() WHERE id = '" + postId + "'",
                delete("/api/v1/posts/" + postId));

        assertThat(status).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE target_id = ?", Integer.class, postId))
                .isZero();
    }

    @Test
    void imageBeingAttachedToAnotherPostIsRefused() throws Exception {
        int status = whileUncommitted("UPDATE media SET owner_id = '" + postId + "' WHERE id = '" + imageId + "'",
                post("/api/v1/posts").content("""
                        {"audience":"FAMILY","content":"Bài thứ hai","mediaIds":["%s"]}
                        """.formatted(imageId)));

        assertThat(status).isEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT owner_id FROM media WHERE id = ?", String.class, imageId))
                .isEqualTo(postId);
    }

    /** Gửi yêu cầu khi một giao dịch khác đã ghi nhưng chưa xác nhận; yêu cầu phải chờ, sau đó mới cho xác nhận. */
    private int whileUncommitted(String change, MockHttpServletRequestBuilder request) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> response = new TransactionTemplate(transactionManager).execute(transaction -> {
                jdbc.update(change);
                Future<Integer> waiting = pool.submit(() -> mvc.perform(request.with(TestLogin.as(author, "MEMBER"))
                        .contentType(MediaType.APPLICATION_JSON)).andReturn().getResponse().getStatus());
                assertThatThrownBy(() -> waiting.get(700, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return waiting;
            });
            return response.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }
}
