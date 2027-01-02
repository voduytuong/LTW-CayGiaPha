package com.giapha.modules.genealogy.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class PersonUpdateRequestTest {
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void acceptsOnlyTheExplicitPairForClearingAMistakenDeathMark() throws Exception {
        var request = json.readValue("{\"isDeceased\":false,\"deathDate\":null}", PersonUpdateRequest.class);

        try (var validator = Validation.buildDefaultValidatorFactory()) {
            assertThat(request.isClearDeathRequest()).isTrue();
            assertThat(validator.getValidator().validate(request)).isEmpty();
        }
    }

    @Test
    void rejectsAnIncompleteDeathClearRequest() throws Exception {
        var request = json.readValue("{\"isDeceased\":false}", PersonUpdateRequest.class);

        try (var validator = Validation.buildDefaultValidatorFactory()) {
            assertThat(request.isClearDeathRequest()).isTrue();
            assertThat(validator.getValidator().validate(request)).isNotEmpty();
        }
    }
}
