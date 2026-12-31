package com.giapha.modules.genealogy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.giapha.common.exception.ApiException;
import com.giapha.common.exception.ErrorCode;
import com.giapha.modules.genealogy.api.PersonCommand;
import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
class GenealogyApiIntegrationTest {
    private static final String DATA = """
            {"fullName":"Nguyễn Văn An","gender":"MALE","birthDate":"1996-06-12",
            "birthplace":"Huế","currentProvince":"Đà Nẵng","note":"Riêng tư","currentAddress":"Nhà A"}
            """;
    private static final String PERSON = "/api/v1/persons/";
    @Autowired private PersonCommand command;
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate db;
    @Autowired private jakarta.persistence.EntityManager em;
    private final UUID family = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final String list = "/api/v1/families/" + family + "/persons";
    private UUID head;
    private UUID member;
    private UUID outsider;

    @BeforeEach
    void prepare() {
        for (UUID id : new UUID[]{family, other}) {
            db.update("insert into family(id,name,created_at,updated_at) values (?,'Họ thử',now(),now())", id.toString());
        }
        head = account(family, null, "BRANCH_ADMIN");
        member = account(family, null, "MEMBER");
        outsider = account(other, null, "BRANCH_ADMIN");
    }

    @Test
    void moduleCommandsShareRulesAndPermissions() {
        var ctx = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.setContext(ctx);
        try {
            ctx.setAuthentication(TestLogin.authentication(head, "MEMBER"));
            var ancestor = new PersonCommand.Profile("An", "MALE", null, 1900,
                    null, null, null, null, null, null);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> command.createPerson(family, ancestor, false))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.VALID_001));
            UUID id = command.createPerson(family, ancestor, true);
            command.updatePerson(family, id, new PersonCommand.Profile("Bình", "MALE", null, 1900,
                    null, null, null, null, null, null));
            assertThat(db.queryForObject("select search_name from person where id=?", String.class, id.toString()))
                    .isEqualTo("binh");
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> command.updatePerson(other, id, ancestor))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.PERM_001));
            ctx.setAuthentication(TestLogin.authentication(outsider, "MEMBER"));
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> command.updatePerson(family, id, ancestor))
                    .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.PERM_001));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void changesAreAuditedAndSoftDeletionHidesTheRecord() throws Exception {
        String id = create(DATA);
        send(head, put(PERSON + id), DATA.replace("Nguyễn Văn An", "Đỗ Đức")).andExpect(status().isOk());
        send(head, get(list).param("q", "do duc"), "").andExpect(jsonPath("$.totalElements").value(1));
        send(head, delete(PERSON + id), "").andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        send(head, get(PERSON + id), "").andExpect(status().isNotFound());
        assertThat(db.queryForObject("select count(*) from person where id=? and deleted_at is not null",
                Integer.class, id)).isOne();
        assertThat(db.queryForList("select action from audit_log where target_id=? and family_id=?",
                String.class, id, family.toString())).containsExactlyInAnyOrder(
                        "PERSON_CREATED", "PERSON_UPDATED", "PERSON_DELETED");
    }

    @Test
    void rejectsCrossFamilyAccessAndOrdinaryMemberWrites() throws Exception {
        String id = create(DATA);
        forbidden(send(outsider, get(list), ""));
        forbidden(send(outsider, get(PERSON + id), ""));
        forbidden(send(outsider, put(PERSON + id), DATA));
        forbidden(send(outsider, delete(PERSON + id), ""));
        forbidden(send(outsider, post(list), DATA));
        forbidden(send(member, post(list), DATA));
        forbidden(send(member, put(PERSON + id), DATA));
        forbidden(send(member, delete(PERSON + id), ""));
    }

    @Test
    void checksOldNewUnassignedAndForeignBranches() throws Exception {
        String a = branch(family, null);
        String child = branch(family, a);
        String b = branch(family, null);
        String foreign = branch(other, null);
        UUID manager = account(family, a, "BRANCH_ADMIN");
        String inside = create(in(child));
        String outside = create(in(b));
        String none = create(DATA);
        send(manager, get(PERSON + inside), "").andExpect(jsonPath("$.data.note").value("Riêng tư"));
        send(manager, get(PERSON + outside), "").andExpect(jsonPath("$.data.note").doesNotHaveJsonPath());
        forbidden(send(manager, put(PERSON + outside), in(a)));
        forbidden(send(manager, put(PERSON + inside), in(b)));
        forbidden(send(manager, put(PERSON + inside), DATA.replace("{", "{\"branchId\":null,")));
        forbidden(send(manager, put(PERSON + none), in(a)));
        forbidden(send(manager, post(list), DATA));
        send(head, post(list), in(foreign)).andExpect(status().isNotFound());
        send(manager, put(PERSON + inside), in(a)).andExpect(status().isOk());
        send(manager, get(list).param("branchId", a).param("gender", "MALE")
                .param("generation", "1").param("isDeceased", "false"), "")
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void linkedAccountAloneCanEditOrdinaryFields() throws Exception {
        String id = create(DATA);
        db.update("update person set user_id=? where id=?", member.toString(), id);
        forbidden(send(head, put(PERSON + id), DATA));
        send(member, put(PERSON + id), DATA).andExpect(status().isOk());
        forbidden(send(member, put(PERSON + id), in(branch(family, null))));
        send(member, put(PERSON + id), DATA.replace("1996-06-12", "2021-04-20"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    @Test
    void birthRulesAndInvalidPayloads() throws Exception {
        for (String payload : new String[]{"\"birthYear\":1996", "\"birthDate\":\"2999-01-01\"",
                "\"birthDate\":\"1990-01-01\",\"birthYear\":1990", "\"birthYear\":0,\"isDeceased\":true",
                "\"birthDate\":\"1990-01-01\",\"userId\":\"x\""}) {
            send(head, post(list), "{\"fullName\":\"An\",\"gender\":\"OTHER\"," + payload + "}")
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALID_001"));
        }
        String id = create("""
                {"fullName":"Tổ tiên","gender":"MALE","birthYear":1850,"isDeceased":true}
                """);
        send(head, get(PERSON + id), "").andExpect(jsonPath("$.data.birthYear").value(1850))
                .andExpect(jsonPath("$.data.birthDate").doesNotHaveJsonPath());
    }

    @Test
    void namesPagesAndFieldsAreFilteredBeforeSerializing() throws Exception {
        String id = create(DATA);
        db.update("insert into profession_profile(id,family_id,person_id,profession,created_at,updated_at)"
                + " values(uuid(),?,?,'Giáo viên',now(),now())", family.toString(), id);
        db.update("insert into education_profile(id,family_id,person_id,school,graduation_year,created_at,updated_at)"
                + " values(uuid(),?,?,'Trường mẫu',2018,now(),now())", family.toString(), id);
        send(outsider, post("/api/v1/families/" + other + "/persons"), DATA).andExpect(status().isCreated());
        for (String q : new String[]{"nguyen van an","Nguyễn Văn An","NGUYEN VAN AN"}) {
            send(member, get(list).param("q", q).param("page","0").param("size","1"), "")
                    .andExpect(jsonPath("$.data[0].id").value(id))
                    .andExpect(jsonPath("$.data[0].currentProvince").value("Đà Nẵng"))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.data[0].birthDate").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.data[0].note").doesNotHaveJsonPath());
        }
        ResultActions detail = send(member, get(PERSON + id), "").andExpect(status().isOk());
        detail.andExpect(jsonPath("$.data.profession").value("Giáo viên"))
                .andExpect(jsonPath("$.data.school").value("Trường mẫu"))
                .andExpect(jsonPath("$.data.graduationYear").value(2018));
        for (String key : new String[]{"birthDate","birthLunarDate","birthplace","note","currentAddress","email","phone","gender"}) {
            detail.andExpect(jsonPath("$.data." + key).doesNotHaveJsonPath());
        }
        send(member, get(list).param("size","101"), "").andExpect(status().isBadRequest());
        send(member, get(list).param("sort","birthDate,asc"), "").andExpect(status().isBadRequest());
        send(member, get(list).param("gender","MALE"), "").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].gender").doesNotHaveJsonPath());
        send(head, get(list).param("q","%"), "").andExpect(jsonPath("$.totalElements").value(0));
        send(head, get(list).param("page","1").param("size","1"), "").andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void childPrivacyTakesPrecedenceAndBothDirectionsBlockDelete() throws Exception {
        String parent = create(DATA);
        String child = create(DATA.replace("1996-06-12", "2021-04-20"));
        db.update("insert into parent_child(id,parent_id,child_id,parent_role,created_at,updated_at)"
                + " values(uuid(),?,?,'FATHER',now(),now())", parent, child);
        send(head, put(PERSON + child), DATA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
        send(head, put(PERSON + parent), DATA.replace("1996-06-12", "2022-01-01"))
                .andExpect(status().isBadRequest());
        for (String id : new String[]{parent,child}) {
            send(head, delete(PERSON + id), "").andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("CONFLICT_001"))
                    .andExpect(jsonPath("$.error.message").value(containsString("quan hệ")));
        }
        for (boolean dead : new boolean[]{false,true}) {
            db.update("update person set is_deceased=? where id=?",dead,child);
            send(member, get(PERSON + child), "").andExpect(jsonPath("$.data.length()").value(3))
                    .andExpect(jsonPath("$.data.birthYear").value(2021))
                    .andExpect(jsonPath("$.data.relationships[0].fullName").value("Nguyễn Văn An"))
                    .andExpect(jsonPath("$.data.relationships[0].note").doesNotHaveJsonPath());
        }
        send(member, get(list).param("isDeceased","true"), "").andExpect(jsonPath("$.totalElements").value(0));
        send(head, get(list).param("generation","2"), "").andExpect(jsonPath("$.data[0].id").value(child));
    }

    @Test
    void marriageAndDeceasedView() throws Exception {
        String first = create(DATA);
        String second = create(DATA);
        db.update("insert into marriage(id,person1_id,person2_id,created_at,updated_at) values(uuid(),?,?,now(),now())",
                first,second);
        send(head, delete(PERSON + second), "").andExpect(status().isConflict());
        db.update("update person set is_deceased=true,death_date='2020-01-02',burial_place='Huế' where id=?",first);
        send(member, get(list).param("isDeceased","true"), "").andExpect(jsonPath("$.totalElements").value(1));
        send(member, get(PERSON + first), "").andExpect(jsonPath("$.data.deathDate").value("2020-01-02"))
                .andExpect(jsonPath("$.data.burialPlace").value("Huế"))
                .andExpect(jsonPath("$.data.note").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.currentProvince").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.relationships").doesNotHaveJsonPath());
    }

    @Test
    void refusesInvalidFiltersAndSearchesLiteralWildcards() throws Exception {
        create(DATA);
        send(head, get(list).param("page","-1"), "").andExpect(status().isBadRequest());
        send(head, get(list).param("size","0"), "").andExpect(status().isBadRequest());
        send(head, get(list).param("generation","0"), "").andExpect(status().isBadRequest());
        send(head, get(list).param("gender","Nam"), "").andExpect(status().isBadRequest());
        send(head, get(list).param("branchId",branch(other,null)), "").andExpect(status().isNotFound());
        send(head, get(list).param("q","_"), "").andExpect(jsonPath("$.totalElements").value(0));
        send(head, get(list).param("q","nguyen").param("sort","createdAt,desc"), "")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void viewAfterSoftUnlinkAndVerifyDenialAcrossFamilies() throws Exception {
        String parent = create(DATA);
        String child = create(DATA.replace("1996-06-12", "2021-04-20"));
        db.update("insert into parent_child(id,parent_id,child_id,parent_role,created_at,updated_at,deleted_at)"
                + " values(uuid(),?,?,'MOTHER',now(),now(),now())",parent,child);
        send(head, delete(PERSON + parent), "").andExpect(status().isOk());
        send(head, get(list), "").andExpect(jsonPath("$.totalElements").value(1));
        send(outsider, get(PERSON + child), "").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PERM_001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WIDOWED", "DIVORCED"})
    void spouseAndChildKeepGeneration(String status) throws Exception {
        String mother = create(DATA);
        for (int i = 0; i < 3; i++) {
            String next = create(DATA);
            parent(mother, next, "MOTHER");
            mother = next;
        }
        String father = create(DATA);
        String child = create(DATA);
        String otherSpouse = create(DATA);
        if (status.equals("WIDOWED")) {
            db.update("update person set is_deceased=true where id=?", father);
        }
        db.update("insert into marriage(id,person1_id,person2_id,status,created_at,updated_at)"
                + " values(uuid(),?,?,?,now(),now()),(uuid(),?,?,'DIVORCED',now(),now())",
                mother, father, status, father, otherSpouse);
        parent(father, child, "FATHER");
        parent(mother, child, "MOTHER");
        send(head, get(PERSON + father), "").andExpect(jsonPath("$.data.generation").value(4));
        send(head, get(PERSON + child), "").andExpect(jsonPath("$.data.generation").value(5));
        send(head, get(list).param("generation", "5"), "").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].id").value(child));
    }

    private void parent(String parent, String child, String role) {
        db.update("insert into parent_child(id,parent_id,child_id,parent_role,created_at,updated_at)"
                + " values(uuid(),?,?,?,now(),now())", parent, child, role);
    }

    @Test
    void missingBranchKeepsAssignmentAndExplicitNullClearsIt() throws Exception {
        String a = branch(family, null);
        String id = create(in(a));
        String own = create(in(a));
        db.update("update person set user_id=? where id=?", member.toString(), own);
        String fourFields = """
                {"fullName":"Lâm An","gender":"FEMALE","birthDate":"1996-01-18","currentProvince":"Đà Nẵng"}
                """;
        send(member, put(PERSON + own), fourFields).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branchId").value(a));
        send(head, put(PERSON + id), fourFields).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branchId").value(a));
        send(head, put(PERSON + id), DATA.replace("{", "{\"branchId\":null,")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branchId").doesNotHaveJsonPath());
        assertThat(db.queryForObject("select branch_id from person where id=?", String.class, id)).isNull();
    }

    @Test
    void rejectLongNoteBeforeDatabaseWrite() throws Exception {
        String id = create(DATA.replace("Riêng tư", "Đ".repeat(2000)));
        for (int count : new int[]{2001, 70000}) {
            String payload = DATA.replace("Riêng tư", "Đ".repeat(count));
            send(head, post(list), payload).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALID_001"));
            send(head, put(PERSON + id), payload).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALID_001"));
        }
    }

    @Test
    void currentMarriageDecidesSpouseGeneration() throws Exception {
        // Ly hôn người đời 2, nay là vợ người đời 3: tính theo hôn nhân hiện tại, không theo mã hôn nhân.
        String root = create(DATA);
        String second = create(DATA);
        String third = create(DATA);
        String wife = create(DATA);
        parent(root, second, "FATHER");
        parent(second, third, "FATHER");
        marriage("00000000-0000-4000-8000-000000000000", second, wife, "DIVORCED");
        marriage("ffffffff-ffff-4fff-8fff-ffffffffffff", third, wife, "MARRIED");
        send(head, get(PERSON + wife), "").andExpect(jsonPath("$.data.generation").value(3));
    }

    private void marriage(String id, String person1, String person2, String status) {
        db.update("insert into marriage(id,person1_id,person2_id,status,created_at,updated_at)"
                + " values(?,?,?,?,now(),now())", id, person1, person2, status);
    }

    @Test
    void blankOptionalTextIsNotStored() throws Exception {
        String id = create(DATA.replace("Riêng tư", "   ").replace("Huế", "").replace("Nhà A", " "));
        ResultActions detail = send(head, get(PERSON + id), "").andExpect(status().isOk());
        for (String key : new String[]{"note", "birthplace", "currentAddress"}) {
            detail.andExpect(jsonPath("$.data." + key).doesNotHaveJsonPath());
        }
    }

    @Test
    void unknownFieldInLunarDateIsRejected() throws Exception {
        String lunar = "\"birthLunarDate\":{\"day\":1,\"month\":2,\"year\":2020,\"leap\":false%s}";
        String person = "{\"fullName\":\"An\",\"gender\":\"MALE\"," + lunar + "}";
        send(head, post(list), person.formatted("")).andExpect(status().isCreated());
        send(head, post(list), person.formatted(",\"leapMonth\":true")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALID_001"));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 50, 850})
    void memberFindsAncestorBornBeforeYear1000(int year) throws Exception {
        create("{\"fullName\":\"Tổ tiên\",\"gender\":\"MALE\",\"birthYear\":" + year + ",\"isDeceased\":true}");
        send(member, get(list).param("isDeceased", "true"), "").andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void deletingBranchHeadLeavesNoPointerToDeletedPerson() throws Exception {
        String branch = branch(family, null);
        String untouched = branch(family, null);
        String id = create(DATA);
        db.update("update branch set head_person_id=?, origin_person_id=? where id=?", id, id, branch);
        send(head, delete(PERSON + id), "").andExpect(status().isOk());
        em.flush();
        assertThat(db.queryForMap("select head_person_id, origin_person_id from branch where id=?", branch).values())
                .containsOnlyNulls();
        assertThat(db.queryForList("select target_id from audit_log where action='BRANCH_UPDATED' and family_id=?",
                String.class, family.toString())).containsExactly(branch).doesNotContain(untouched);
    }

    @Test
    void contactsOnlyForOwnerAndAuthorizedManagers() throws Exception {
        String a = branch(family, null);
        String id = create(in(a));
        UUID owner = account(family, a, "MEMBER");
        UUID outside = account(family, branch(family, null), "BRANCH_ADMIN");
        db.update("update person set user_id=? where id=?", owner.toString(), id);
        db.update("update users set phone='0900000000' where id=?", owner.toString());
        for (UUID user : new UUID[]{head, owner, account(family, a, "BRANCH_ADMIN")}) {
            send(user, get(PERSON + id), "").andExpect(jsonPath("$.data.email").value(owner + "@example.com"))
                    .andExpect(jsonPath("$.data.phone").value("0900000000"));
        }
        for (UUID user : new UUID[]{member, outside}) {
            send(user, get(PERSON + id), "").andExpect(jsonPath("$.data.email").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.data.phone").doesNotHaveJsonPath());
            send(user, get(list), "").andExpect(jsonPath("$.data[0].email").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.data[0].phone").doesNotHaveJsonPath());
        }
    }

    private String avatarPayload(UUID owner, String purpose, String mime) {
        String file = UUID.randomUUID().toString();
        db.update("""
                insert into media(id,family_id,owner_type,storage_key,mime_type,file_size,created_at,updated_at)
                values (?,?,?,?,?,100,now(),now())
                """, file, owner.toString(), purpose, file, mime);
        return DATA.replace("{", "{\"avatarMediaId\":\"" + file + "\",");
    }

    @Test
    void onlyAvatarImagesFromTheSameFamilyCanBeAssigned() throws Exception {
        String id = create(DATA);
        String image = avatarPayload(family, "AVATAR", "image/png");
        send(head, put(PERSON + id), image).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarMediaId").value((String) JsonPath.read(image, "$.avatarMediaId")));
        forbidden(send(head, put(PERSON + id), avatarPayload(other, "AVATAR", "image/png")));
        send(head, post(list), avatarPayload(family, "AVATAR", "application/pdf"))
                .andExpect(status().isBadRequest());
        send(head, post(list), avatarPayload(family, "POST", "image/jpeg"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filtersIncludeAdultsWithoutDisclosingHiddenFields() throws Exception {
        String a = branch(family, null);
        create(in(a));
        create(in(a).replace("1996-06-12", "2021-06-12"));
        String deceased = create(in(a));
        db.update("update person set is_deceased=true,death_date='2020-01-01' where id=?", deceased);
        send(member, get(list).param("gender", "MALE").param("generation", "1").param("branchId", a), "")
                .andExpect(jsonPath("$.totalElements").value(2));
        send(member, get(list).param("isDeceased", "false"), "").andExpect(jsonPath("$.totalElements").value(1));
    }

    private String create(String json) throws Exception {
        return JsonPath.read(send(head, post(list), json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.data.id");
    }

    private String in(String branch) {
        return DATA.replace("{", "{\"branchId\":\"" + branch + "\",");
    }

    private String branch(UUID id, String parent) {
        String branch = UUID.randomUUID().toString();
        db.update("insert into branch(id,family_id,name,parent_branch_id,created_at,updated_at)"
                + " values(?,?,'Chi',?,now(),now())",branch,id.toString(),parent);
        return branch;
    }

    private UUID account(UUID id, String branch, String role) {
        UUID uid = UUID.randomUUID();
        db.update("insert into users(id,email,password_hash,full_name,search_name,date_of_birth,created_at,updated_at)"
                + " values(?,?,'x','An','an','1990-01-01',now(),now())",uid.toString(),uid+"@example.com");
        db.update("insert into member_verification(id,user_id,family_id,branch_id,role,status,created_at,updated_at)"
                + " values(uuid(),?,?,?,?,'APPROVED',now(),now())",uid.toString(),id.toString(),branch,role);
        return uid;
    }

    private ResultActions send(UUID user, MockHttpServletRequestBuilder req, String body) throws Exception {
        // Mỗi yêu cầu trong giao dịch kiểm thử phải đọc lại dữ liệu vừa thay đổi.
        em.flush();
        em.clear();
        return mvc.perform(req.with(TestLogin.as(user,"MEMBER")).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void forbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("PERM_001"));
    }
}
