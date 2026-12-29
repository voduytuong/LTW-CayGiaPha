package com.giapha.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.giapha.common.web.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/** Mọi lỗi phải ra đúng dạng {success, error: {code, message, details}}. */
class GlobalExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SampleController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    void successWithoutDataKeepsDataNullAndHidesError() throws Exception {
        mvc.perform(get("/empty"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"success": true, "data": null}
                        """, true));
    }

    @Test
    void apiExceptionUsesStatusAndDefaultMessageOfItsCode() throws Exception {
        mvc.perform(get("/no-permission"))
                .andExpect(status().isForbidden())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "PERM_001",
                         "message": "Bạn không có quyền thực hiện thao tác này", "details": null}}
                        """, true));
    }

    @Test
    void invalidFieldReportsMessageUnderThatField() throws Exception {
        mvc.perform(get("/invalid-field"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"endAt": "Phải sau thời gian bắt đầu"}}}
                        """, true));
    }

    @Test
    void rateLimitedSendsRetryAfterHeader() throws Exception {
        mvc.perform(get("/too-fast"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "42"));
    }

    @Test
    void beanValidationReportsEachInvalidField() throws Exception {
        mvc.perform(post("/people").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"fullName": "Bạn chưa nhập họ tên"}}}
                        """, true));
    }

    @Test
    void wrongTypeInBodyNamesTheField() throws Exception {
        mvc.perform(post("/people").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\": \"An\", \"birthDate\": \"31-12-1990\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"birthDate": "Giá trị không đúng định dạng"}}}
                        """, true));
    }

    @Test
    void brokenJsonIsBadRequestNotServerError() throws Exception {
        mvc.perform(post("/people").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": null}}
                        """, true));
    }

    @Test
    void wrongPathVariableAndMissingParameterNameTheField() throws Exception {
        mvc.perform(get("/people/khong-phai-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\": {\"details\": {\"id\": \"Giá trị không đúng định dạng\"}}}"));
        mvc.perform(get("/search"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\": {\"details\": {\"q\": \"Thiếu tham số bắt buộc\"}}}"));
    }

    @Test
    void constraintOnQueryParameterNamesTheParameter() throws Exception {
        mvc.perform(get("/list").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "VALID_001", "message": "Dữ liệu không hợp lệ",
                         "details": {"size": "Tối đa 100"}}}
                        """, true));
    }

    @Test
    void wrongContentTypeIsBadRequestNotServerError() throws Exception {
        mvc.perform(post("/people").contentType(MediaType.TEXT_PLAIN).content("An"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"error\": {\"code\": \"VALID_001\"}}"));
    }

    @Test
    void brokenMultipartIsBadRequestNotServerError() throws Exception {
        mvc.perform(post("/broken-upload"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("{\"success\": false, \"error\": {\"code\": \"VALID_001\"}}"));
    }

    @Test
    void tooLargeUploadIsStillReportedAsFile001() throws Exception {
        mvc.perform(post("/too-large-upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(content().json("{\"success\": false, \"error\": {\"code\": \"FILE_001\"}}"));
    }

    @Test
    void unsupportedMethodIsReportedAsNotFound() throws Exception {
        mvc.perform(delete("/empty"))
                .andExpect(status().isNotFound())
                .andExpect(content().json("{\"success\": false, \"error\": {\"code\": \"NOT_FOUND_001\"}}"));
    }

    @Test
    void unexpectedErrorDoesNotLeakInternalMessage() throws Exception {
        String body = mvc.perform(get("/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"success": false, "error": {"code": "SERVER_001",
                         "message": "Đã xảy ra lỗi hệ thống, vui lòng thử lại sau", "details": null}}
                        """, true))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("jdbc:mysql", "Exception");
    }

    record PersonRequest(@NotBlank(message = "Bạn chưa nhập họ tên") String fullName, LocalDate birthDate) {
    }

    @RestController
    static class SampleController {

        @GetMapping("/empty")
        ApiResponse<Void> empty() {
            return ApiResponse.ok(null);
        }

        @GetMapping("/no-permission")
        void noPermission() {
            throw new ApiException(ErrorCode.PERM_001);
        }

        @GetMapping("/invalid-field")
        void invalidField() {
            throw ApiException.invalidField("endAt", "Phải sau thời gian bắt đầu");
        }

        @GetMapping("/too-fast")
        void tooFast() {
            throw ApiException.rateLimited(42);
        }

        @PostMapping("/people")
        ApiResponse<String> create(@Valid @RequestBody PersonRequest request) {
            return ApiResponse.ok(request.fullName());
        }

        @GetMapping("/people/{id}")
        ApiResponse<UUID> find(@PathVariable("id") UUID id) {
            return ApiResponse.ok(id);
        }

        @GetMapping("/search")
        ApiResponse<String> search(@RequestParam("q") String q) {
            return ApiResponse.ok(q);
        }

        @GetMapping("/list")
        ApiResponse<Integer> list(@RequestParam("size") @Max(value = 100, message = "Tối đa 100") int size) {
            return ApiResponse.ok(size);
        }

        @PostMapping("/broken-upload")
        void brokenUpload() {
            throw new MultipartException("no multipart boundary was found");
        }

        @PostMapping("/too-large-upload")
        void tooLargeUpload() {
            throw new MaxUploadSizeExceededException(10);
        }

        @GetMapping("/crash")
        void crash() {
            throw new IllegalStateException("jdbc:mysql://may-chu-noi-bo:3306/giapha");
        }
    }
}
