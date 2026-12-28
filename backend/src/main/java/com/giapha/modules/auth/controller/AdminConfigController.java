package com.giapha.modules.auth.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.auth.dto.ConfigResponse;
import com.giapha.modules.auth.dto.ConfigUpdateRequest;
import com.giapha.modules.auth.service.ConfigService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cấu hình hệ thống (FR-87, UC29). Tên hàm trùng operationId trong docs/openapi/auth.yaml. */
@RestController
@RequestMapping("/api/v1/admin/configs")
public class AdminConfigController {

    private final ConfigService configService;

    public AdminConfigController(ConfigService configService) {
        this.configService = configService;
    }

    @GetMapping
    public ApiResponse<List<ConfigResponse>> listConfigs() {
        return ApiResponse.ok(configService.list());
    }

    @PatchMapping
    public ApiResponse<List<ConfigResponse>> updateConfigs(@Valid @RequestBody ConfigUpdateRequest request) {
        return ApiResponse.ok(configService.update(request));
    }
}
