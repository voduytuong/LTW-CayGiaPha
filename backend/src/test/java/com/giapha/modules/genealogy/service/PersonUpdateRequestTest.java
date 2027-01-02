package com.giapha.modules.genealogy.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.giapha.modules.genealogy.dto.PersonUpdateRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PersonUpdateRequestTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void distinguishesOmittedAvatarFromExplicitClear() throws Exception {
        PersonUpdateRequest omitted = json.readValue("""
                {"fullName":"An","gender":"MALE"}
                """, PersonUpdateRequest.class);
        PersonUpdateRequest clear = json.readValue("""
                {"fullName":"An","gender":"MALE","avatarMediaId":null}
                """, PersonUpdateRequest.class);

        assertThat(omitted.avatarMediaIdSet()).isFalse();
        assertThat(clear.avatarMediaIdSet()).isTrue();
        assertThat(clear.resolve(UUID.randomUUID()).avatarMediaId()).isNull();
    }
}
