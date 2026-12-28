package com.giapha.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.support.IntegrationTest;
import com.giapha.support.TestLogin;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class SecurityConfigIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void healthIsPublicAndHidesDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\": \"UP\"}", true));
    }

    @Test
    void healthAnswersHeadRequestOfContainerCheck() throws Exception {
        // wget --spider trong health check của Docker gửi HEAD, không gửi GET.
        mvc.perform(head("/actuator/health")).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/users", "/api/v1/auth/login", "/api/v1/auth/refresh",
            "/api/v1/auth/password-resets"})
    void accountApisAreReachableWithoutLogin(String path) throws Exception {
        int status = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getStatus();

        assertThat(status).isNotIn(401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/users", "/api/v1/users/me", "/api/v1/families", "/actuator/env"})
    void everythingElseNeedsLogin(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "AUTH_002",
                         "message": "Phiên đăng nhập đã hết hạn", "details": null}}
                        """, true));
    }

    @Test
    void unknownApiAfterLoginIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/khong-co").with(TestLogin.as(UUID.randomUUID(), "MEMBER")))
                .andExpect(status().isNotFound())
                .andExpect(content().json("{\"success\": false, \"error\": {\"code\": \"NOT_FOUND_001\"}}"));
    }

    @Test
    void swaggerOpensAtSwaggerPathAndServesHandWrittenContract() throws Exception {
        mvc.perform(get("/swagger/"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/swagger/swagger-ui/index.html"));
        mvc.perform(get("/swagger/swagger-ui/index.html")).andExpect(status().isOk());

        String contract = mvc.perform(get("/swagger/openapi/auth.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(contract).contains("operationId: registerUser");
    }
}
