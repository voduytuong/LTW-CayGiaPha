package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.PersonQuery;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;

@IntegrationTest
class PersonQueryIntegrationTest {
    @Autowired private PersonQuery query;
    @Autowired private JdbcTemplate db;

    @Test
    void treeUsesApprovedFamilyAndOmitsDeletedAndPrivateData() {
        UUID user = UUID.randomUUID();
        UUID family = family();
        UUID other = family();
        UUID child = person(family, false);
        UUID ancestor = person(family, false);
        db.update("update person set birth_date='1900-03-01',is_deceased=true,death_date='1980-01-18' where id=?",
                ancestor.toString());
        UUID removed = person(family, true);
        UUID outside = person(other, false);
        db.update("insert into users(id,email,password_hash,full_name,search_name,date_of_birth,created_at,updated_at)"
                + " values(?,?,'x','An','an','1990-01-01',now(),now())", user.toString(), user + "@example.com");
        db.update("insert into member_verification(id,user_id,family_id,role,status,created_at,updated_at)"
                + " values(uuid(),?,?,'MEMBER','APPROVED',now(),now())", user.toString(), family.toString());
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(TestLogin.authentication(user, "MEMBER"));
        SecurityContextHolder.setContext(context);
        try {
            var node = query.getPerson(child);
            assertThat(node.fullName()).isEqualTo("An");
            assertThat(node.gender()).isNull();
            assertThat(node.isDeceased()).isNull();
            assertThat(node.avatarMediaId()).isNull();
            assertThat(node.deathYear()).isNull();
            var elder = query.getPerson(ancestor);
            assertThat(elder.deathYear()).isEqualTo(1980);
            assertThat(query.listByFamily(family)).containsExactlyInAnyOrder(node, elder);
            assertThatThrownBy(() -> query.getPerson(removed)).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.NOT_FOUND_001));
            assertThatThrownBy(() -> query.getPerson(outside)).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
            assertThatThrownBy(() -> query.listByFamily(other)).isInstanceOfSatisfying(ApiException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.PERM_001));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID family() {
        UUID id = UUID.randomUUID();
        db.update("insert into family(id,name,created_at,updated_at) values (?,'Họ thử',now(),now())", id.toString());
        return id;
    }

    private UUID person(UUID family, boolean deleted) {
        UUID id = UUID.randomUUID();
        db.update("insert into person(id,family_id,full_name,search_name,gender,birth_date,avatar_media_id,"
                + "created_at,updated_at,deleted_at) values(?,?,'An','an','OTHER',current_date - interval 5 year,"
                + "uuid(),now(),now(),if(?,now(),null))", id.toString(), family.toString(), deleted);
        return id;
    }
}
