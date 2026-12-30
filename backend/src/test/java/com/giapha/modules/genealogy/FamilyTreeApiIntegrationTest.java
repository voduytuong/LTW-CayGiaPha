
package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.service.TreeService;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;

@IntegrationTest
class FamilyTreeApiIntegrationTest {

    @Autowired private TreeService service;
    @Autowired private JdbcTemplate db;

    @Test
    void treeChecksPermissionDepthAndPrivacy() {
        UUID user = UUID.randomUUID();
        UUID family = family();
        UUID other = family();

        UUID child = person(family);
        UUID outside = person(other);

        db.update(
            "insert into users(id,email,password_hash,full_name,"
            + "search_name,date_of_birth,created_at,updated_at)"
            + " values(?,?,'x','An','an','1990-01-01',now(),now())",
            user.toString(), user + "@example.com"
        );

        db.update(
            "insert into member_verification(id,user_id,family_id,"
            + "role,status,created_at,updated_at)"
            + " values(uuid(),?,?,'MEMBER','APPROVED',now(),now())",
            user.toString(), family.toString()
        );

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
            TestLogin.authentication(user, "MEMBER")
        );
        SecurityContextHolder.setContext(context);

        try {
            var tree = service.loadTree(family, null, 3);

            assertThat(tree.nodes()).hasSize(1);
            assertThat(tree.edges()).isEmpty();

            var node = tree.nodes().get(0);

            assertThat(node.id()).isEqualTo(child);
            assertThat(node.gender()).isNull();
            assertThat(node.isDeceased()).isNull();
            assertThat(node.hasMoreChildren()).isFalse();

            var subtree = service.loadTree(family, child, 1);
            assertThat(subtree.nodes()).hasSize(1);

            assertThatThrownBy(
                () -> service.loadTree(family, null, 11)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.VALID_001));

            assertThatThrownBy(
                () -> service.loadTree(family, null, 0)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.VALID_001));

            assertThatThrownBy(
                () -> service.loadTree(other, null, 3)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.PERM_001));

            assertThatThrownBy(
                () -> service.loadTree(family, outside, 3)
            ).isInstanceOfSatisfying(ApiException.class,
                ex -> assertThat(ex.getCode())
                    .isEqualTo(ErrorCode.PERM_001));

        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID family() {
        UUID id = UUID.randomUUID();

        db.update(
            "insert into family(id,name,created_at,updated_at)"
            + " values(?,'Test family',now(),now())",
            id.toString()
        );

        return id;
    }

    private UUID person(UUID family) {
        UUID id = UUID.randomUUID();

        db.update(
            "insert into person(id,family_id,full_name,search_name,"
            + "gender,birth_date,created_at,updated_at)"
            + " values(?,?,'An','an','OTHER',"
            + "current_date - interval 5 year,now(),now())",
            id.toString(), family.toString()
        );

        return id;
    }
}
