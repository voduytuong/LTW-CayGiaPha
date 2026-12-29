package com.giapha.modules.community.controller;

import com.giapha.common.web.ApiResponse;
import com.giapha.modules.community.dto.MediaResponse;
import com.giapha.modules.community.service.MediaService;
import com.giapha.modules.community.service.MediaService.MediaContent;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Tải lên và đọc tệp dùng chung có kiểm quyền (NFR-20). Tên hàm trùng operationId trong community-events.yaml. */
@RestController
@RequestMapping("/api/v1/media")
public class MediaController {

    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MediaResponse> uploadMedia(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "purpose", required = false) String purpose,
            @RequestParam(value = "familyId", required = false) UUID familyId) {
        return ApiResponse.ok(mediaService.upload(file, purpose, familyId));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> downloadMedia(@PathVariable UUID id) {
        MediaContent content = mediaService.download(id);
        String filename = content.originalName() != null ? content.originalName() : "file";
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.mimeType()))
                .contentLength(content.fileSize())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .body(content.resource());
    }
}
