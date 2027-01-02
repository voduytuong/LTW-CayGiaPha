package com.giapha.modules.directory.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.directory.dto.EducationProfileRequest;
import com.giapha.modules.directory.dto.EducationProfileResponse;
import com.giapha.modules.directory.service.EducationProfileService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/directory/members/{id}/education-profile")
public class EducationProfileController {
    private final EducationProfileService service;

    public EducationProfileController(EducationProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<EducationProfileResponse> read(@PathVariable UUID id) {
        return ApiResponse.ok(service.read(id));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<EducationProfileResponse>> update(@PathVariable UUID id,
            @Valid @RequestBody EducationProfileRequest request) {
        var result = service.update(id, request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.ok(result.profile()));
    }
}