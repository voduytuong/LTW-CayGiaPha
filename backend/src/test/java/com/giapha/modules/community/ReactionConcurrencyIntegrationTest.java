package com.giapha.modules.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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
 * Hai yêu cầu thả cảm xúc từ cùng một người đến cùng lúc phải chờ khóa bài (findActiveForUpdate)
 * để không chèn trùng khóa duy nhất active_key và không trả lỗi 500 (FR-68).
 */
@IntegrationTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReactionConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private final String familyId = UUID.randomUUID().toString();
    private final UUID member = UUID.randomUUID();
    private final String postId = UUID.randomUUID().toString();

    @BeforeEach
    void insertPost() {
        jdbc.update("INSERT INTO family (id, name, created_at, updated_at)"
                + " VALUES (?, 'Họ thử', UTC_TIMESTAMP(), UTC_TIMESTAMP())", familyId);
        jdbc.update("INSERT INTO users (id, email, password_hash, full_name, search_name, date_of_birth,"
                        + " created_at, updated_at) VALUES (?, ?, 'x', 'Người thử', 'nguoi thu', '1990-01-01',"
                        + " UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                member.toString(), member + "@reaction-concurrency.example.com");
        jdbc.update("INSERT INTO member_verification (id, user_id, family_id, role, status, created_at, updated_at)"
                        + " VALUES (?, ?, ?, 'MEMBER', 'APPROVED', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                UUID.randomUUID().toString(), member.toString(), familyId);
        jdbc.update("INSERT INTO post (id, family_id, author_id, content, created_at, updated_at)"
                + " VALUES (?, ?, ?, 'Bài thử đồng thời', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                postId, familyId, member.toString());
    }

    @AfterEach
    void deleteTestData() {
        for (String table : new String[]{"reaction", "audit_log", "media", "post", "member_verification"}) {
            jdbc.update("DELETE FROM " + table + " WHERE family_id = ?", familyId);
        }
        jdbc.update("DELETE FROM users WHERE id = ?", member.toString());
        jdbc.update("DELETE FROM family WHERE id = ?", familyId);
    }

    @Test
    void twoRapidUpsertsBySameUser_doNotDuplicateOrReturn500() throws Exception {
        int status = whilePostLocked(() -> {
            jdbc.queryForObject("SELECT id FROM post WHERE id = ? FOR UPDATE", String.class, postId);
            jdbc.update("INSERT INTO reaction (id, family_id, post_id, user_id, reaction_type, created_at, updated_at)"
                            + " VALUES (?, ?, ?, ?, 'LIKE', UTC_TIMESTAMP(), UTC_TIMESTAMP())",
                    UUID.randomUUID().toString(), familyId, postId, member.toString());
        }, put("/api/v1/posts/" + postId + "/reactions").content("{\"reactionType\":\"LOVE\"}"));

        assertThat(status).isEqualTo(200);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM reaction WHERE post_id = ? AND user_id = ? AND deleted_at IS NULL",
                Integer.class, postId, member.toString())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT reaction_type FROM reaction WHERE post_id = ? AND user_id = ? AND deleted_at IS NULL",
                String.class, postId, member.toString())).isEqualTo("LOVE");
    }

    @Test
    void reactingWhilePostIsBeingDeleted_returns404AndInsertsNothing() throws Exception {
        int status = whilePostLocked(
                () -> jdbc.update("UPDATE post SET deleted_at = UTC_TIMESTAMP() WHERE id = ?", postId),
                put("/api/v1/posts/" + postId + "/reactions").content("{\"reactionType\":\"LIKE\"}"));

        assertThat(status).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reaction WHERE post_id = ?", Integer.class, postId))
                .isZero();
    }

    private int whilePostLocked(Runnable uncommittedWork, MockHttpServletRequestBuilder request) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> response = new TransactionTemplate(transactionManager).execute(transaction -> {
                uncommittedWork.run();
                Future<Integer> waiting = pool.submit(() -> mvc.perform(request.with(TestLogin.as(member, "MEMBER"))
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
